package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The Sorter job: a chest in her hand. The copper golem's work (Tricky Trials' {@code CopperGolemTransport}, 1.21's
 * {@code TransportItemsBetweenContainers}), from an input container her master shows her: sneak-right-click a
 * container holding a chest, and the nearest Sorter maid of yours within 16 blocks takes it as her input.
 *
 * <p>She takes up to 16 of the first stack in the input that has somewhere to go, walks to the nearest chest or trapped chest within 32 blocks
 * across and 8 up or down that already holds that item (or, with none, the nearest empty one), opens it a moment, and
 * puts them in. A chest
 * that takes nothing is remembered for 5 minutes (10 at most). When nothing fits she puts the rest back and rests 7
 * seconds. She never takes from a chest other than her input.
 */
public class SorterMode extends TriggerJob {

    public static final String MODE = "Sorter";
    static final String NBT_INPUT = "maidcompanions:sorterInput";
    static final int CARRY = 16;
    static final double REACH_SQ = 3.5 * 3.5;
    static final int PAUSE = 20;
    static final int REST = 140;
    static final long VISITED_TICKS = 6000;
    static final int MAX_VISITED = 10;

    @Nullable
    private BlockPos input;

    public SorterMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.sorter.triggers;
    }

    @Override
    public int priority() {
        return 6550;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(27, new Sort(this));
    }

    @Nullable
    public BlockPos input() {
        return input;
    }

    public void setInput(@Nullable BlockPos pos) {
        this.input = pos == null ? null : pos.toImmutable();
    }

    /** She doesn't pick up drops while sorting: her inventory carries the sorting. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return false;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        if (input != null) {
            nbt.setLong(NBT_INPUT, input.toLong());
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        input = nbt.hasKey(NBT_INPUT) ? BlockPos.fromLong(nbt.getLong(NBT_INPUT)) : null;
    }

    @Nullable
    public static IItemHandler handler(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile == null || tile.isInvalid() || !tile.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null)) {
            return null;
        }
        return tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
    }

    /** The Sorter maid this player's sneak-click goes to: theirs, within 16 blocks, the nearest. */
    @Nullable
    public static SorterMode nearestSorter(EntityPlayer player) {
        SorterMode best = null;
        double bestD = 16 * 16;
        for (EntityLittleMaid maid : player.world.getEntitiesWithinAABB(EntityLittleMaid.class, player.getEntityBoundingBox().grow(16))) {
            EntityModeBase job = maid.jobController.getActiveModeClass();
            double d = maid.getDistanceSq(player);
            if (job instanceof SorterMode && maid.isMaidContractOwner(player) && d < bestD) {
                best = (SorterMode) job;
                bestD = d;
            }
        }
        return best;
    }

    /** Sneak-right-clicking a container with a Sorter trigger in hand: it becomes your nearest Sorter's input. */
    public static final class Show {
        @SubscribeEvent(priority = EventPriority.HIGH)
        public void onClick(PlayerInteractEvent.RightClickBlock event) {
            EntityPlayer player = event.getEntityPlayer();
            if (!player.isSneaking() || event.getHand() != EnumHand.MAIN_HAND || !isTrigger(event.getItemStack())
                    || handler(event.getWorld(), event.getPos()) == null) {
                return;
            }
            event.setCanceled(true);
            if (event.getWorld().isRemote) {
                return;
            }
            SorterMode sorter = nearestSorter(player);
            if (sorter == null) {
                player.sendStatusMessage(new TextComponentTranslation("maidcompanions.sorter.none"), true);
                return;
            }
            sorter.setInput(event.getPos());
            sorter.owner.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.5F, 1.5F);
            player.sendStatusMessage(new TextComponentTranslation("maidcompanions.sorter.input",
                    event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()), true);
        }
    }

    static boolean isTrigger(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (String id : ModConfig.sorter.triggers) {
            Item item = Registries.item(id);
            if (item == stack.getItem()) {
                return true;
            }
        }
        return false;
    }

    /** The trip: take at the input, carry, put away. Steers her path itself (no mutex), like the other work goals. */
    static final class Sort extends EntityAIBase {
        enum Step { TAKE, PUT, RETURN }

        private final SorterMode job;
        private final EntityLittleMaid maid;
        private final Map<BlockPos, Long> visited = new HashMap<BlockPos, Long>();
        private Step step = Step.TAKE;
        @Nullable
        private BlockPos target;
        /** What she carries this trip, one of it, and how many. */
        private ItemStack kind = ItemStack.EMPTY;
        private int carrying;
        private int wait;
        private int rest;
        private int travel;
        /** The chest she has open (its lid up), if any. */
        @Nullable
        private TileEntityChest open;

        Sort(SorterMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (rest > 0) {
                rest--;
                return false;
            }
            return !maid.world.isRemote && job.working() && job.input != null && handler(maid.world, job.input) != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void resetTask() {
            target = null;
            close();
        }

        /** Opens the chest at {@code at} as a player would: its lid rises, with its sound. @return whether it was a chest */
        private boolean open(BlockPos at) {
            close();
            TileEntity tile = maid.world.getTileEntity(at);
            if (!(tile instanceof TileEntityChest) || tile.isInvalid()) {
                return false;
            }
            open = (TileEntityChest) tile;
            open.openInventory(maid.maidAvatar);
            return true;
        }

        private void close() {
            if (open != null) {
                if (!open.isInvalid()) {
                    open.closeInventory(maid.maidAvatar);
                }
                open = null;
            }
        }

        @Override
        public void updateTask() {
            if (target == null) {
                target = step == Step.PUT ? findOutput() : job.input;
                travel = 0;
                wait = 0;
                if (target == null) {
                    // Nothing fits: back to the input with it, then rest.
                    step = Step.RETURN;
                    target = job.input;
                }
            }
            maid.getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 30.0F, 30.0F);
            if (maid.getDistanceSqToCenter(target) > REACH_SQ) {
                if (travel++ % 20 == 0 && !maid.getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0)
                        && travel > 1) {
                    giveUp();
                } else if (travel > 400) {
                    giveUp();
                }
                return;
            }
            maid.getNavigator().clearPath();
            if (wait++ == 0 && !open(target)) {
                maid.world.playSound(null, target, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.4F, 1.0F);
            }
            if (wait < PAUSE) {
                return;
            }
            act();
            close();
        }

        private void giveUp() {
            if (step == Step.PUT && target != null) {
                visited.put(target, maid.world.getTotalWorldTime());
            }
            target = null;
            if (step != Step.PUT) {
                rest = REST;
            }
        }

        private void act() {
            World world = maid.world;
            BlockPos at = target;
            target = null;
            IItemHandler h = handler(world, at);
            if (h == null) {
                return;
            }
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
            if (step == Step.TAKE) {
                carrying = take(h);
                if (carrying > 0) {
                    step = Step.PUT;
                } else {
                    rest = REST;
                }
            } else if (step == Step.PUT) {
                int put = put(h, carrying);
                carrying -= put;
                if (carrying <= 0) {
                    step = Step.TAKE;
                    maid.addMaidExperience(0.5F);
                } else {
                    visited.put(at, world.getTotalWorldTime());
                }
            } else {
                carrying -= put(h, carrying);
                step = Step.TAKE;
                carrying = 0;
                rest = REST;
            }
        }

        /**
         * Up to 16 of the first stack in the input that has a chest to go to, into her inventory. A stack with nowhere
         * to go stays put: she never carries it out only to bring it back. @return how many
         */
        private int take(IItemHandler h) {
            java.util.List<ItemStack> nowhere = new java.util.ArrayList<ItemStack>();
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (s.isEmpty()) {
                    continue;
                }
                boolean known = false;
                for (ItemStack n : nowhere) {
                    known |= ItemHandlerHelper.canItemStacksStack(n, s);
                }
                if (known) {
                    continue;
                }
                kind = s.copy();
                kind.setCount(1);
                if (findOutput() == null) {
                    nowhere.add(kind);
                    continue;
                }
                ItemStack got = h.extractItem(i, Math.min(CARRY, s.getCount()), false);
                if (got.isEmpty()) {
                    continue;
                }
                kind = got.copy();
                kind.setCount(1);
                int n = got.getCount();
                maid.maidInventory.addItemStackToInventory(got);
                if (!got.isEmpty()) {
                    // No room for all of it: the rest goes back.
                    ItemStack back = ItemHandlerHelper.insertItem(h, got, false);
                    n -= got.getCount();
                    if (!back.isEmpty()) {
                        maid.entityDropItem(back, 0.5F);
                    }
                }
                maid.maidInventory.markDirty();
                return n;
            }
            return 0;
        }

        /** Moves up to {@code max} of what she carries from her inventory into {@code h}. @return how many went in */
        private int put(IItemHandler h, int max) {
            int moved = 0;
            for (int i = 0; i < Maids.mainSlots() && moved < max; i++) {
                ItemStack s = maid.maidInventory.getStackInSlot(i);
                if (s.isEmpty() || !ItemHandlerHelper.canItemStacksStack(s, kind)) {
                    continue;
                }
                ItemStack offer = s.copy();
                offer.setCount(Math.min(s.getCount(), max - moved));
                ItemStack left = ItemHandlerHelper.insertItemStacked(h, offer, false);
                int n = offer.getCount() - left.getCount();
                s.shrink(n);
                if (s.isEmpty()) {
                    maid.maidInventory.setInventorySlotContents(i, ItemStack.EMPTY);
                }
                moved += n;
            }
            maid.maidInventory.markDirty();
            return moved;
        }

        /** The nearest chest (or trapped chest) holding what she carries, else the nearest empty one; not yet tried. */
        @Nullable
        BlockPos findOutput() {
            World world = maid.world;
            long now = world.getTotalWorldTime();
            for (Iterator<Map.Entry<BlockPos, Long>> it = visited.entrySet().iterator(); it.hasNext(); ) {
                if (now - it.next().getValue() > VISITED_TICKS) {
                    it.remove();
                }
            }
            if (visited.size() > MAX_VISITED) {
                visited.clear();
            }
            int r = ModConfig.sorter.range;
            BlockPos at = maid.getPosition();
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            // A chest already holding it wins over an empty one, however near.
            boolean bestHolds = false;
            for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
                for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                    if (!world.isBlockLoaded(new BlockPos(cx << 4, 64, cz << 4))) {
                        continue;
                    }
                    Chunk chunk = world.getChunk(cx, cz);
                    for (TileEntity tile : chunk.getTileEntityMap().values()) {
                        BlockPos p = tile.getPos();
                        if (!(tile instanceof TileEntityChest) || tile.isInvalid() || p.equals(job.input) || visited.containsKey(p)
                                || Math.abs(p.getY() - at.getY()) > 8 || Math.abs(p.getX() - at.getX()) > r || Math.abs(p.getZ() - at.getZ()) > r) {
                            continue;
                        }
                        double d = p.distanceSq(at);
                        int fit = fit(handler(world, p));
                        if (fit == 0 || bestHolds && fit == 1) {
                            continue;
                        }
                        boolean holds = fit == 2;
                        if (holds && !bestHolds || d < bestD) {
                            best = p.toImmutable();
                            bestD = d;
                            bestHolds = holds;
                        }
                    }
                }
            }
            return best;
        }

        /** Empty, or already holding what she carries (with room). */
        boolean accepts(@Nullable IItemHandler h) {
            return fit(h) > 0;
        }

        /** 2: holds what she carries, with room; 1: empty; 0: neither. */
        int fit(@Nullable IItemHandler h) {
            if (h == null) {
                return 0;
            }
            boolean empty = true;
            boolean holds = false;
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) {
                    empty = false;
                    if (ItemHandlerHelper.canItemStacksStack(s, kind)) {
                        holds = true;
                    }
                }
            }
            if (holds && ItemHandlerHelper.insertItemStacked(h, kind.copy(), true).isEmpty()) {
                return 2;
            }
            return empty ? 1 : 0;
        }
    }
}
