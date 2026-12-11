package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.compat.UpdateAquatic;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMHurtByTarget;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMNearestAttackableTarget;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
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
    /** Thrown tridents that hurt what they hit, all harpooners: for tests. */
    public static int hits;
    /** Ahead of LittleMaidReengaged's melee (6). */
    static final int THROW_PRIORITY = 5;
    /** Closer than this she uses melee. */
    static final double MIN_RANGE = 4.0;
    static final int COOLDOWN = 40;
    /** A player's throw speed (the drowned's is 1.6): flatter and surer at range. */
    public static final float SPEED = 2.5F;
    static final float INACCURACY = 1.0F;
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

    /** Throws a copy of her trident at {@code target}, leading it and allowing for the drop ({@link #aim}). */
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
        double[] aim = aim(t.posX, t.posY, t.posZ, target);
        t.shoot(aim[0], aim[1], aim[2], SPEED, INACCURACY);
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
     * Where to throw from {@code (x, y, z)} to hit {@code target}: the trident's own flight (in air each tick it moves,
     * then slows by 0.99 and falls by 0.05) at {@link #SPEED}, on the low arc, aimed where the target will be when it
     * arrives (its last tick's move, kept up for the flight). @return the throw's direction
     */
    public static double[] aim(double x, double y, double z, EntityLivingBase target) {
        double vx = target.posX - target.lastTickPosX;
        double vz = target.posZ - target.lastTickPosZ;
        if (vx * vx + vz * vz > 1.0) {
            // Not a walk: a teleport, or a target that hasn't moved yet since it appeared.
            vx = 0;
            vz = 0;
        }
        double tx = target.posX;
        double tz = target.posZ;
        double ty = target.getEntityBoundingBox().minY + target.height * 0.5;
        double pitch = 0.0;
        for (int pass = 0; pass < 3; pass++) {
            double dx = tx - x;
            double dz = tz - z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            double dy = ty - y;
            // The pitch whose flight crosses the target's distance at its height: higher pitch, higher crossing.
            double lo = -Math.PI / 4;
            double hi = Math.PI / 4;
            int ticks = 0;
            for (int i = 0; i < 24; i++) {
                pitch = (lo + hi) / 2;
                double[] r = fly(pitch, flat);
                ticks = (int) r[1];
                if (r[0] < dy) {
                    lo = pitch;
                } else {
                    hi = pitch;
                }
            }
            tx = target.posX + vx * ticks;
            tz = target.posZ + vz * ticks;
        }
        double dx = tx - x;
        double dz = tz - z;
        double flat = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
        return new double[] {dx / flat * Math.cos(pitch), Math.sin(pitch), dz / flat * Math.cos(pitch)};
    }

    /** A throw at {@code pitch} (radians, up positive): its height when {@code flat} blocks out, and the ticks taken. */
    public static double[] fly(double pitch, double flat) {
        double h = SPEED * Math.cos(pitch);
        double v = SPEED * Math.sin(pitch);
        double across = 0;
        double up = 0;
        for (int tick = 1; tick <= 200; tick++) {
            double nextAcross = across + h;
            double nextUp = up + v;
            if (nextAcross >= flat) {
                double f = h <= 0 ? 1 : (flat - across) / h;
                return new double[] {up + v * f, tick};
            }
            across = nextAcross;
            up = nextUp;
            h *= 0.99;
            v = v * 0.99 - 0.05;
        }
        return new double[] {-1.0E9, 200};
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
        public void onHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
            Entity direct = event.getSource().getImmediateSource();
            if (direct != null && direct.getTags().contains(HARPOON_TAG)) {
                hits++;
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
