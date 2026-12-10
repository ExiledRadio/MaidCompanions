package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.compat.UpdateAquatic;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMHurtByTarget;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMNearestAttackableTarget;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The Harpooner job (Update Aquatic Backport): a trident in her hand. She picks targets as a Fencer does and throws at
 * them from range, as a drowned does: the thrown trident is a copy of hers (its enchantments too, but not Loyalty or
 * Riptide, which would leave it hanging around her), it can't be picked up, and each throw wears her trident by one.
 * Up close she fights with LittleMaidReengaged's ordinary melee.
 */
public class HarpoonerMode extends TriggerJob {

    public static final String MODE = "Harpooner";
    /** Tridents thrown, all harpooners: for tests. */
    public static int thrown;
    /** Ahead of LittleMaidReengaged's melee (6). */
    static final int THROW_PRIORITY = 5;
    /** Closer than this she uses melee. */
    static final double MIN_RANGE = 4.0;
    static final int COOLDOWN = 40;
    public static final String HARPOON_TAG = "maidcompanions:harpoon";
    /** A thrown copy that never lands is gone after this long. */
    static final int HARPOON_LIFE = 200;

    public HarpoonerMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.harpooner.triggers;
    }

    @Nullable
    @Override
    protected Class<?> triggerClass() {
        return UpdateAquatic.tridentItem();
    }

    @Override
    public int priority() {
        return 6570;
    }

    @Override
    protected EntityAITasks targeting(EntityAITasks defaultTargeting) {
        EntityAITasks t = new EntityAITasks(owner.world.profiler);
        t.addTask(1, new EntityAILMHurtByTarget(owner, false));
        t.addTask(2, new EntityAILMNearestAttackableTarget<EntityLivingBase>(owner, EntityLivingBase.class, 0, true));
        return t;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(THROW_PRIORITY, new Throw(this));
    }

    @Override
    public boolean setMode(String mode) {
        if (MODE.equals(mode)) {
            owner.setBloodsuck(false);
            owner.aiAttack.setEnable(true);
            owner.aiShooting.setEnable(false);
            return true;
        }
        return false;
    }

    ItemStack trident() {
        ItemStack s = owner.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
        Class<?> c = UpdateAquatic.tridentItem();
        return c != null && c.isInstance(s.getItem()) ? s : ItemStack.EMPTY;
    }

    /** Throws a copy of her trident at {@code target}, as Update Aquatic's drowned aim. */
    void hurl(EntityLivingBase target) {
        ItemStack held = trident();
        if (held.isEmpty()) {
            return;
        }
        ItemStack copy = held.copy();
        copy.setCount(1);
        Map<Enchantment, Integer> ench = EnchantmentHelper.getEnchantments(copy);
        for (Iterator<Enchantment> it = ench.keySet().iterator(); it.hasNext(); ) {
            ResourceLocation id = it.next().getRegistryName();
            if (id != null && ("loyalty".equals(id.getPath()) || "riptide".equals(id.getPath()))) {
                it.remove();
            }
        }
        EnchantmentHelper.setEnchantments(ench, copy);
        EntityArrow t = UpdateAquatic.thrown(owner.world, owner, copy);
        double dx = target.posX - owner.posX;
        double dy = target.getEntityBoundingBox().minY + target.height / 3.0F - t.posY;
        double dz = target.posZ - owner.posZ;
        double flat = MathHelper.sqrt(dx * dx + dz * dz);
        t.shoot(dx, dy + flat * 0.2, dz, 1.6F, 4.0F);
        owner.world.spawnEntity(t);
        thrown++;
        // The copy must never be picked up, or every throw is a free trident. LittleMaidReengaged marks arrows near a
        // maid as pickable and has her take them, so it is removed as it lands (Harpoons).
        t.pickupStatus = EntityArrow.PickupStatus.DISALLOWED;
        t.addTag(HARPOON_TAG);
        Harpoons.flying.add(t);
        com.exiledradio.maidcompanions.lmr.Maids.swing(owner);
        SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(UpdateAquatic.MOD_ID, "item.trident.throw"));
        if (sound != null) {
            owner.world.playSound(null, owner.posX, owner.posY, owner.posZ, sound, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        }
        held.damageItem(1, owner);
        owner.maidInventory.markDirty();
    }

    /**
     * Removes her thrown copies as they land, or after {@link #HARPOON_LIFE} ticks, and any that come back with a chunk.
     */
    public static final class Harpoons {
        static final List<EntityArrow> flying = new ArrayList<EntityArrow>();

        @SubscribeEvent
        public void onTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || flying.isEmpty()) {
                return;
            }
            for (Iterator<EntityArrow> it = flying.iterator(); it.hasNext(); ) {
                EntityArrow t = it.next();
                if (t.isDead) {
                    it.remove();
                } else if (UpdateAquatic.inGround(t) || t.ticksExisted > HARPOON_LIFE) {
                    t.setDead();
                    it.remove();
                }
            }
        }

        @SubscribeEvent
        public void onJoin(EntityJoinWorldEvent event) {
            if (!event.getWorld().isRemote && event.getEntity() instanceof EntityArrow && event.getEntity().getTags().contains(HARPOON_TAG)
                    && !flying.contains(event.getEntity())) {
                // Not cancelled: a cancelled join from a loading chunk stays in the chunk's entity list.
                event.getEntity().setDead();
            }
        }
    }

    /** Throws from range while she sees the target; stands still to throw, closes in when too far. */
    static final class Throw extends EntityAIBase {
        private final HarpoonerMode job;
        private final EntityLittleMaid maid;
        private int cooldown;
        private int seen;
        /** The target she throws at: LittleMaidReengaged's melee clears hers as this goal takes over from it. */
        @Nullable
        private EntityLivingBase locked;

        Throw(HarpoonerMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(3);
        }

        @Nullable
        private EntityLivingBase target() {
            EntityLivingBase t = maid.getAttackTarget();
            if (t == null && locked != null && locked.isEntityAlive()) {
                maid.setAttackTarget(locked);
                t = locked;
            }
            return t != null && t.isEntityAlive() ? t : null;
        }

        private boolean inRange(EntityLivingBase t) {
            double d = maid.getDistanceSq(t);
            double max = ModConfig.harpooner.range;
            return d >= MIN_RANGE * MIN_RANGE && d <= max * max;
        }

        @Override
        public boolean shouldExecute() {
            EntityLivingBase t = target();
            return !maid.world.isRemote && job.working() && t != null && !job.trident().isEmpty() && inRange(t);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void startExecuting() {
            locked = target();
        }

        @Override
        public void resetTask() {
            seen = 0;
            locked = null;
        }

        @Override
        public void updateTask() {
            EntityLivingBase t = target();
            if (t == null) {
                return;
            }
            maid.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);
            boolean sees = maid.getEntitySenses().canSee(t);
            seen = sees ? seen + 1 : 0;
            if (!sees) {
                maid.getNavigator().tryMoveToEntityLiving(t, 1.0);
                return;
            }
            maid.getNavigator().clearPath();
            if (cooldown > 0) {
                cooldown--;
            } else if (seen >= 5) {
                job.hurl(t);
                cooldown = COOLDOWN;
            }
        }
    }
}
