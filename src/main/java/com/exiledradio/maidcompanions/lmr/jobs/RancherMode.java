package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTrigger;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTriggerRegisterHelper;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The Rancher job: a lead in her hand. She breeds the animals around her with food from her own inventory (whatever
 * each animal takes for breeding, modded ones too), two at a time, while there are fewer than {@code rancher.cap}
 * grown animals of that kind near her; she also feeds the young to grow them faster. Tamed pets and maids are never
 * fed.
 */
public class RancherMode extends EntityModeBase {

    public static final String MODE = "Rancher";
    public static final String TRIGGER = "Rancher:Trigger";

    public RancherMode(EntityLittleMaid maid) {
        super(maid);
    }

    @Override
    public void init() {
        Map<Item, ModeTrigger.Status> defaults = new HashMap<Item, ModeTrigger.Status>();
        for (String id : ModConfig.rancher.triggers) {
            Item item = Registries.item(id);
            if (item != null) {
                defaults.put(item, ModeTrigger.Status.TRIGGER);
            }
        }
        ModeTriggerRegisterHelper.register(MODE, TRIGGER, defaults);
    }

    @Override
    public int priority() {
        return 6520;
    }

    @Override
    public void addEntityMode(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        owner.addMaidMode(MODE, new EntityAITasks[] {defaultMove, defaultTargeting});
        defaultMove.addTask(27, new Feed(owner));
    }

    @Override
    protected boolean isTriggerItem(String mode, ItemStack stack) {
        return !stack.isEmpty() && MODE.equals(mode) && owner.getModeTrigger().isTriggerable(TRIGGER, stack);
    }

    @Override
    public boolean changeMode(EntityPlayer player) {
        if (isTriggerItem(MODE, owner.getHandSlotForModeChange())) {
            owner.setMaidMode(MODE);
            return true;
        }
        return false;
    }

    @Override
    public boolean setMode(String mode) {
        if (MODE.equals(mode)) {
            owner.setBloodsuck(false);
            owner.aiAttack.setEnable(false);
            owner.aiShooting.setEnable(false);
            return true;
        }
        return false;
    }

    @Override
    public int getNextEquipItem(String mode) {
        if (MODE.equals(mode) && isTriggerItem(mode, owner.getHandSlotForModeChange())) {
            return InventoryLittleMaid.handInventoryOffset;
        }
        return -1;
    }

    /** She picks up what animals eat, and anything a pen drops. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return !owner.isMaidWait();
    }

    /** Her feed stays with her: the porter leaves food any animal near her would breed on. */
    @Override
    public boolean isCancelPutChestItemStack(String mode, ItemStack stack, int slot) {
        if (!MODE.equals(mode)) {
            return false;
        }
        for (EntityAnimal a : owner.world.getEntitiesWithinAABB(EntityAnimal.class, owner.getEntityBoundingBox().grow(16))) {
            if (a.isBreedingItem(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Animals she may feed: not pets, not maids, not dead. */
    static boolean livestock(EntityAnimal a) {
        return a.isEntityAlive() && !(a instanceof EntityLittleMaid) && !(a instanceof EntityTameable && ((EntityTameable) a).isTamed());
    }

    /** Her main-inventory slot holding food this animal takes, or -1. */
    static int feedSlot(EntityLittleMaid maid, EntityAnimal a) {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack s = maid.maidInventory.getStackInSlot(i);
            if (!s.isEmpty() && !Maids.isContractFood(s) && a.isBreedingItem(s)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Who to feed now: two grown animals of one kind ready to breed (while that kind is under the cap), else young ones
     * when {@code rancher.feedYoung}. Each one only if she has its food.
     */
    public static List<EntityAnimal> plan(EntityLittleMaid maid) {
        int range = ModConfig.rancher.range;
        List<EntityAnimal> all = maid.world.getEntitiesWithinAABB(EntityAnimal.class, maid.getEntityBoundingBox().grow(range, 4, range));
        Map<Class<?>, List<EntityAnimal>> kinds = new HashMap<Class<?>, List<EntityAnimal>>();
        for (EntityAnimal a : all) {
            if (livestock(a) && Work.allowed(maid, a.getPosition())) {
                List<EntityAnimal> list = kinds.get(a.getClass());
                if (list == null) {
                    kinds.put(a.getClass(), list = new ArrayList<EntityAnimal>());
                }
                list.add(a);
            }
        }
        List<EntityAnimal> young = new ArrayList<EntityAnimal>();
        for (List<EntityAnimal> kind : kinds.values()) {
            int grown = 0;
            List<EntityAnimal> ready = new ArrayList<EntityAnimal>();
            for (EntityAnimal a : kind) {
                if (a.isChild()) {
                    if (feedSlot(maid, a) >= 0) {
                        young.add(a);
                    }
                    continue;
                }
                grown++;
                if (a.getGrowingAge() == 0 && !a.isInLove() && feedSlot(maid, a) >= 0) {
                    ready.add(a);
                }
            }
            long inLove = kind.stream().filter(EntityAnimal::isInLove).count();
            if (grown < ModConfig.rancher.cap && ready.size() + inLove >= 2 && !ready.isEmpty()) {
                // One more is enough when another is already waiting in love.
                List<EntityAnimal> pair = new ArrayList<EntityAnimal>(ready.subList(0, Math.min(ready.size(), inLove > 0 ? 1 : 2)));
                return pair;
            }
        }
        if (ModConfig.rancher.feedYoung && !young.isEmpty()) {
            return young.subList(0, 1);
        }
        return new ArrayList<EntityAnimal>();
    }

    /** Feeds one animal as a player would: one of its food, then love (grown) or growth (young). */
    public static boolean feed(EntityLittleMaid maid, EntityAnimal a) {
        int slot = feedSlot(maid, a);
        if (slot < 0 || !livestock(a)) {
            return false;
        }
        EntityPlayer avatar = maid.maidAvatar;
        if (a.isChild()) {
            a.ageUp((int) ((float) (-a.getGrowingAge() / 20) * 0.1F), true);
        } else if (a.getGrowingAge() == 0 && !a.isInLove()) {
            a.setInLove(avatar);
        } else {
            return false;
        }
        ItemStack s = maid.maidInventory.getStackInSlot(slot);
        s.shrink(1);
        if (s.isEmpty()) {
            maid.maidInventory.setInventorySlotContents(slot, ItemStack.EMPTY);
        }
        maid.maidInventory.markDirty();
        maid.swingArm(EnumHand.MAIN_HAND);
        if (maid.world instanceof WorldServer) {
            ((WorldServer) maid.world).spawnParticle(EnumParticleTypes.HEART, a.posX, a.posY + a.height, a.posZ, 1, 0.2, 0.2, 0.2, 0.0);
        }
        maid.addMaidExperience(0.5F);
        return true;
    }

    /** Walks to each animal of the plan and feeds it. Steers her path itself (no mutex), like the other work goals. */
    static final class Feed extends EntityAIBase {
        static final double REACH_SQ = 2.5 * 2.5;
        static final int GIVE_UP = 300;

        private final EntityLittleMaid maid;
        private final LinkedList<EntityAnimal> queue = new LinkedList<EntityAnimal>();
        private int cooldown;
        private int ticks;

        Feed(EntityLittleMaid maid) {
            this.maid = maid;
            setMutexBits(0);
        }

        private boolean active() {
            return MODE.equals(maid.getMaidModeString()) && !maid.isMaidWaitEx() && maid.isContractEX();
        }

        @Override
        public boolean shouldExecute() {
            if (--cooldown > 0 || maid.world.isRemote || !active()) {
                return false;
            }
            cooldown = 40;
            queue.clear();
            queue.addAll(plan(maid));
            return !queue.isEmpty();
        }

        @Override
        public void startExecuting() {
            ticks = 0;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return !queue.isEmpty() && ticks < GIVE_UP && active();
        }

        @Override
        public void updateTask() {
            ticks++;
            EntityAnimal a = current();
            if (a == null) {
                return;
            }
            maid.getLookHelper().setLookPositionWithEntity(a, 30.0F, 30.0F);
            if (maid.getDistanceSq(a) > REACH_SQ) {
                if (ticks % 10 == 1) {
                    maid.getNavigator().tryMoveToEntityLiving(a, 1.0);
                }
                return;
            }
            maid.getNavigator().clearPath();
            feed(maid, a);
            queue.removeFirst();
        }

        @Nullable
        private EntityAnimal current() {
            while (!queue.isEmpty() && !livestock(queue.getFirst())) {
                queue.removeFirst();
            }
            return queue.isEmpty() ? null : queue.getFirst();
        }

        @Override
        public void resetTask() {
            queue.clear();
        }
    }
}
