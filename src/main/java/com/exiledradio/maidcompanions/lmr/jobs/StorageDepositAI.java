package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.api.event.EventLMRE;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * A maid working on her own (freedom) with a full inventory empties it into a nearby container of any kind: a barrel,
 * a shulker box, an Iron Chest, Sophisticated Storage, anything with an item handler and enough slots.
 * LittleMaidReengaged's own porter only fills vanilla chests, so while one is in its reach (10 blocks) this leaves it
 * to her.
 *
 * <p>She keeps what LittleMaidReengaged's porter keeps (each job's own "don't store" rule), her sugar and cake, and
 * whatever a {@link EventLMRE.ItemPutChestEvent} handler cancels. A container that takes nothing is skipped for a
 * minute.
 */
public class StorageDepositAI extends EntityAIBase {

    static final double REACH_SQ = 3.0 * 3.0;
    /** LittleMaidReengaged's porter looks this far for a vanilla chest (squared distance 100). */
    static final double LMR_CHEST_SQ = 10.0 * 10.0;
    static final int CHECK_EVERY = 20;
    static final int GIVE_UP_TICKS = 400;
    static final long SKIP_TICKS = 1200;

    private final EntityLittleMaid maid;
    @Nullable
    private BlockPos target;
    private int cooldown;
    private int ticks;
    private final Map<BlockPos, Long> skipped = new HashMap<BlockPos, Long>();

    public StorageDepositAI(EntityLittleMaid maid) {
        this.maid = maid;
        // No movement lock: LittleMaidReengaged's block search (priority 4) holds it the whole time a full maid works
        // on her own, so a goal that wanted it would never run. This one steers her path itself instead.
        setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        if (--cooldown > 0) {
            return false;
        }
        cooldown = CHECK_EVERY;
        if (!ModConfig.porter.enabled || maid.world.isRemote || !wants(maid)) {
            return false;
        }
        target = find(maid);
        return target != null;
    }

    /** On her own, contracted, not told to wait, and nothing more fits. */
    public static boolean wants(EntityLittleMaid maid) {
        return maid.isFreedom() && maid.isContractEX() && !maid.isMaidWaitEx()
                && maid.maidInventory.getFirstEmptyStack() == -1;
    }

    @Override
    public void startExecuting() {
        ticks = 0;
        moveTo();
    }

    private void moveTo() {
        if (target != null) {
            maid.getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        }
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null && ticks < GIVE_UP_TICKS && wants(maid) && handler(maid.world, target) != null;
    }

    @Override
    public void updateTask() {
        ticks++;
        if (target == null) {
            return;
        }
        maid.getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 30.0F, 30.0F);
        if (maid.getDistanceSqToCenter(target) > REACH_SQ) {
            if (ticks % 10 == 0 && !headingThere()) {
                moveTo();
            }
            return;
        }
        int moved = deposit(maid, target);
        if (moved == 0) {
            skipped.put(target, maid.world.getTotalWorldTime());
        }
        target = null;
    }

    /** Whether her current path ends by the target (another goal may have given her a path of its own). */
    private boolean headingThere() {
        net.minecraft.pathfinding.Path path = maid.getNavigator().getPath();
        if (path == null || path.isFinished() || path.getFinalPathPoint() == null) {
            return false;
        }
        net.minecraft.pathfinding.PathPoint end = path.getFinalPathPoint();
        return target != null && target.distanceSq(end.x, end.y, end.z) <= 4.0;
    }

    @Override
    public void resetTask() {
        if (target != null && ticks >= GIVE_UP_TICKS) {
            skipped.put(target, maid.world.getTotalWorldTime());
        }
        target = null;
        maid.getNavigator().clearPath();
    }

    /** Puts what she may store into the container at {@code pos}. @return how many items went in */
    public static int deposit(EntityLittleMaid maid, BlockPos pos) {
        World world = maid.world;
        IItemHandler handler = handler(world, pos);
        if (handler == null) {
            return 0;
        }
        TileEntity tile = world.getTileEntity(pos);
        int moved = 0;
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack stack = maid.maidInventory.getStackInSlot(i);
            if (stack.isEmpty() || Maids.isContractFood(stack) || maid.jobController.isCancelPutChestItemStack(stack, i)) {
                continue;
            }
            if (tile instanceof IInventory && MinecraftForge.EVENT_BUS.post(new EventLMRE.ItemPutChestEvent(maid, (IInventory) tile, stack, i))) {
                continue;
            }
            ItemStack left = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
            int n = stack.getCount() - left.getCount();
            if (n > 0) {
                moved += n;
                maid.maidInventory.setInventorySlotContents(i, left.isEmpty() ? ItemStack.EMPTY : left);
            }
        }
        if (moved > 0) {
            maid.maidInventory.markDirty();
            maid.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            if (tile != null) {
                tile.markDirty();
            }
        }
        return moved;
    }

    /** The nearest container she may use, or null; null too while LittleMaidReengaged has a vanilla chest for her. */
    @Nullable
    public BlockPos find(EntityLittleMaid maid) {
        World world = maid.world;
        long now = world.getTotalWorldTime();
        for (Iterator<Map.Entry<BlockPos, Long>> it = skipped.entrySet().iterator(); it.hasNext(); ) {
            if (now - it.next().getValue() > SKIP_TICKS) {
                it.remove();
            }
        }
        int range = ModConfig.porter.range;
        double best = Double.MAX_VALUE;
        BlockPos found = null;
        BlockPos at = maid.getPosition();
        for (int cx = (at.getX() - range) >> 4; cx <= (at.getX() + range) >> 4; cx++) {
            for (int cz = (at.getZ() - range) >> 4; cz <= (at.getZ() + range) >> 4; cz++) {
                if (!world.isBlockLoaded(new BlockPos(cx << 4, 64, cz << 4))) {
                    continue;
                }
                Chunk chunk = world.getChunk(cx, cz);
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    if (tile.isInvalid()) {
                        continue;
                    }
                    BlockPos pos = tile.getPos();
                    double d = maid.getDistanceSqToCenter(pos);
                    if (tile instanceof TileEntityChest && ((TileEntityChest) tile).getSizeInventory() >= 18 && d <= LMR_CHEST_SQ) {
                        return null;
                    }
                    if (d > range * range || d >= best || tile instanceof TileEntityChest || !storage(tile) || skipped.containsKey(pos)
                            || maid.jobController.isUsingTile(tile)) {
                        continue;
                    }
                    best = d;
                    found = pos.toImmutable();
                }
            }
        }
        return found;
    }

    /** A container for storing in: enough slots, not a machine, not on the blacklist. */
    static boolean storage(TileEntity tile) {
        if (tile instanceof TileEntityFurnace || tile instanceof TileEntityBrewingStand) {
            return false;
        }
        IItemHandler handler = tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)
                ? tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null) : null;
        if (handler == null || handler.getSlots() < ModConfig.porter.minSlots) {
            return false;
        }
        String block = String.valueOf(tile.getBlockType().getRegistryName());
        return !Arrays.asList(ModConfig.porter.blacklist).contains(block);
    }

    @Nullable
    static IItemHandler handler(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile == null || tile.isInvalid() || !tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)) {
            return null;
        }
        return tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
    }
}
