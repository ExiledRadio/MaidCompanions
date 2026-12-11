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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

/**
 * The Porter job: a chest minecart in her hand. Her master shows her a drop-off: sneak-right-click a container holding
 * a chest minecart, and the nearest Porter maid of yours within 16 blocks delivers there.
 *
 * <p>She makes delivery runs for your other maids working on their own (freedom mode) within
 * {@code porter.haulRange} (32) blocks of the drop-off: the one with the most to give, once she has at least
 * {@code porter.haulAt} (9) stacks to spare, or a full inventory. She walks over and takes all of it but what that
 * maid's job keeps (seeds, feed, torches, her sugar and cake), then carries it to the drop-off and puts it in, lid and
 * all. A full drop-off is tried again in a minute. Sorters and Merchants are skipped: their inventory is their work.
 */
public class PorterMode extends TriggerJob {

    public static final String MODE = "Porter";
    static final String NBT_DROPOFF = "maidcompanions:porterDropoff";
    static final double REACH_SQ = 3.0 * 3.0;
    static final double HAND_OVER_SQ = 2.5 * 2.5;
    static final int LOOK_EVERY = 40;
    static final int GIVE_UP = 400;
    static final int FULL_WAIT = 1200;
    static final int PAUSE = 10;
    /** Jobs whose inventory is their work. */
    static final List<String> SKIPPED = Arrays.asList(MODE, SorterMode.MODE, MerchantMode.MODE);
    /** Loads handed over, all porters: for tests. */
    public static int loads;
    /** Items put in a drop-off, all porters: for tests. */
    public static int delivered;

    @Nullable
    private BlockPos dropoff;

    public PorterMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.porter.triggers;
    }

    @Override
    public int priority() {
        return 6600;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(27, new Run(this));
    }

    @Nullable
    public BlockPos dropoff() {
        return dropoff;
    }

    public void setDropoff(@Nullable BlockPos pos) {
        this.dropoff = pos == null ? null : pos.toImmutable();
    }

    /** She doesn't pick up drops: her inventory carries the loads. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return false;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        if (dropoff != null) {
            nbt.setLong(NBT_DROPOFF, dropoff.toLong());
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        dropoff = nbt.hasKey(NBT_DROPOFF) ? BlockPos.fromLong(nbt.getLong(NBT_DROPOFF)) : null;
    }

    /** What {@code worker} may hand over from slot {@code i}: not her sugar or cake, nor what her job keeps. */
    static boolean spare(EntityLittleMaid worker, ItemStack stack, int i) {
        return !stack.isEmpty() && !Maids.isContractFood(stack) && !worker.jobController.isCancelPutChestItemStack(stack, i);
    }

    /** {@link #spare}, for tests. */
    public static boolean spareFor(EntityLittleMaid worker, ItemStack stack, int i) {
        return spare(worker, stack, i);
    }

    /** How many stacks {@code worker} has to spare. */
    static int spareStacks(EntityLittleMaid worker) {
        int n = 0;
        for (int i = 0; i < Maids.mainSlots(); i++) {
            if (spare(worker, worker.maidInventory.getStackInSlot(i), i)) {
                n++;
            }
        }
        return n;
    }

    /** Whether {@code worker} is one of hers to haul for: same master, on her own, a job that isn't skipped. */
    boolean haulsFor(EntityLittleMaid worker) {
        UUID mine = owner.getOwnerId();
        if (worker == owner || !worker.isEntityAlive() || mine == null || !mine.equals(worker.getOwnerId()) || !worker.isContractEX()
                || !worker.isFreedom()) {
            return false;
        }
        EntityModeBase job = worker.jobController.getActiveModeClass();
        return !SKIPPED.contains(worker.getMaidModeString()) && !(job instanceof PorterMode);
    }

    /** The maid with the most to give that is ready for a run, or null. */
    @Nullable
    EntityLittleMaid findWorker() {
        if (dropoff == null) {
            return null;
        }
        int r = ModConfig.porter.haulRange;
        EntityLittleMaid best = null;
        int bestN = 0;
        for (EntityLittleMaid m : owner.world.getEntitiesWithinAABB(EntityLittleMaid.class,
                new net.minecraft.util.math.AxisAlignedBB(dropoff).grow(r, 8, r))) {
            if (!haulsFor(m)) {
                continue;
            }
            int n = spareStacks(m);
            boolean ready = n >= ModConfig.porter.haulAt || n > 0 && m.maidInventory.getFirstEmptyStack() == -1;
            if (ready && n > bestN) {
                best = m;
                bestN = n;
            }
        }
        return best;
    }

    /** Takes what {@code worker} spares into her own inventory. @return how many items */
    int take(EntityLittleMaid worker) {
        int moved = 0;
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack s = worker.maidInventory.getStackInSlot(i);
            if (!spare(worker, s, i)) {
                continue;
            }
            int before = s.getCount();
            ItemStack offer = s.copy();
            owner.maidInventory.addItemStackToInventory(offer);
            int n = before - offer.getCount();
            if (n <= 0) {
                break;
            }
            moved += n;
            worker.maidInventory.setInventorySlotContents(i, offer.isEmpty() ? ItemStack.EMPTY : offer);
        }
        if (moved > 0) {
            worker.maidInventory.markDirty();
            owner.maidInventory.markDirty();
            Maids.swing(owner);
            Maids.swing(worker);
            owner.world.playSound(null, owner.posX, owner.posY, owner.posZ, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.NEUTRAL, 0.4F, 1.2F);
            loads++;
        }
        return moved;
    }

    /** Whether she carries anything to deliver. */
    boolean carrying() {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            if (spare(owner, owner.maidInventory.getStackInSlot(i), i)) {
                return true;
            }
        }
        return false;
    }

    /** The nearest Porter maid of this player's within 16 blocks. */
    @Nullable
    public static PorterMode nearestPorter(EntityPlayer player) {
        PorterMode best = null;
        double bestD = 16 * 16;
        for (EntityLittleMaid maid : player.world.getEntitiesWithinAABB(EntityLittleMaid.class, player.getEntityBoundingBox().grow(16))) {
            EntityModeBase job = maid.jobController.getActiveModeClass();
            double d = maid.getDistanceSq(player);
            if (job instanceof PorterMode && maid.isMaidContractOwner(player) && d < bestD) {
                best = (PorterMode) job;
                bestD = d;
            }
        }
        return best;
    }

    static boolean isTrigger(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (String id : ModConfig.porter.triggers) {
            Item item = Registries.item(id);
            if (item == stack.getItem()) {
                return true;
            }
        }
        return false;
    }

    /** Sneak-right-clicking a container with a Porter trigger in hand: it becomes your nearest Porter's drop-off. */
    public static final class Show {
        @SubscribeEvent(priority = EventPriority.HIGH)
        public void onClick(PlayerInteractEvent.RightClickBlock event) {
            EntityPlayer player = event.getEntityPlayer();
            if (!player.isSneaking() || event.getHand() != EnumHand.MAIN_HAND || !isTrigger(event.getItemStack())
                    || SorterMode.handler(event.getWorld(), event.getPos()) == null) {
                return;
            }
            event.setCanceled(true);
            if (event.getWorld().isRemote) {
                return;
            }
            PorterMode porter = nearestPorter(player);
            if (porter == null) {
                player.sendStatusMessage(new TextComponentTranslation("maidcompanions.porter.none"), true);
                return;
            }
            porter.setDropoff(event.getPos());
            porter.owner.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.5F, 1.5F);
            player.sendStatusMessage(new TextComponentTranslation("maidcompanions.porter.dropoff",
                    event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()), true);
        }
    }

    /** The run: to a worker, take her load, to the drop-off, put it in. Steers her path itself (no mutex). */
    static final class Run extends EntityAIBase {
        private final PorterMode job;
        private final EntityLittleMaid maid;
        @Nullable
        private EntityLittleMaid worker;
        private boolean delivering;
        private int travel;
        private int wait;
        private int look;
        private int fullUntil;
        @Nullable
        private TileEntityChest open;
        private final Map<EntityLittleMaid, Integer> skip = new HashMap<EntityLittleMaid, Integer>();

        Run(PorterMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || !job.working() || job.dropoff == null || SorterMode.handler(maid.world, job.dropoff) == null) {
                return false;
            }
            if (worker != null || delivering) {
                return true;
            }
            if (job.carrying() && job.ticks() >= fullUntil) {
                start(null);
                return true;
            }
            if (--look > 0) {
                return false;
            }
            look = LOOK_EVERY;
            EntityLittleMaid w = job.findWorker();
            if (w != null && (!skip.containsKey(w) || skip.get(w) <= job.ticks())) {
                start(w);
                return true;
            }
            return false;
        }

        private void start(@Nullable EntityLittleMaid w) {
            worker = w;
            delivering = w == null;
            travel = 0;
            wait = 0;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return !maid.world.isRemote && job.working() && job.dropoff != null && (worker != null || delivering);
        }

        @Override
        public void resetTask() {
            close();
            worker = null;
            delivering = false;
        }

        @Override
        public void updateTask() {
            if (delivering) {
                deliver();
            } else if (worker != null) {
                fetch();
            }
        }

        private void fetch() {
            EntityLittleMaid w = worker;
            if (!job.haulsFor(w)) {
                worker = null;
                return;
            }
            maid.getLookHelper().setLookPositionWithEntity(w, 30.0F, 30.0F);
            if (maid.getDistanceSq(w) > HAND_OVER_SQ) {
                if (travel++ % 20 == 0) {
                    maid.getNavigator().tryMoveToEntityLiving(w, 1.0);
                }
                if (travel > GIVE_UP) {
                    skip.put(w, job.ticks() + FULL_WAIT);
                    worker = null;
                }
                return;
            }
            maid.getNavigator().clearPath();
            w.getNavigator().clearPath();
            if (++wait < PAUSE) {
                return;
            }
            job.take(w);
            worker = null;
            if (job.carrying()) {
                start(null);
            }
        }

        private void deliver() {
            BlockPos at = job.dropoff;
            maid.getLookHelper().setLookPosition(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30.0F, 30.0F);
            if (maid.getDistanceSqToCenter(at) > REACH_SQ) {
                if (travel++ % 20 == 0) {
                    maid.getNavigator().tryMoveToXYZ(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
                }
                if (travel > GIVE_UP) {
                    fullUntil = job.ticks() + FULL_WAIT;
                    delivering = false;
                }
                return;
            }
            maid.getNavigator().clearPath();
            if (wait++ == 0 && !open(at)) {
                maid.world.playSound(null, at, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.4F, 1.0F);
            }
            if (wait < PAUSE) {
                return;
            }
            int moved = StorageDepositAI.deposit(maid, at);
            delivered += moved;
            close();
            if (moved > 0) {
                maid.addMaidExperience(0.5F);
            }
            if (job.carrying()) {
                // The drop-off is full: try again later.
                fullUntil = job.ticks() + FULL_WAIT;
            }
            delivering = false;
        }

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
    }
}
