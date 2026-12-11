package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.compat.TrickyTrials;
import com.exiledradio.maidcompanions.lmr.Maids;
import com.exiledradio.maidcompanions.lmr.combat.FriendlyFire;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMHurtByTarget;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMNearestAttackableTarget;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

/**
 * The Lancer job (Tricky Trials Backport): a spear in her hand. She picks targets as a Fencer does and jabs with
 * LittleMaidReengaged's own melee. Her power move, on a cooldown ({@code lancer.chargeCooldown}, 8 seconds), is the
 * <b>lunge charge</b>: with a foe 3 to 10 blocks off and in sight she raises the spear (its right-click charge, with
 * its sound) for half a second, then dashes straight at it and runs it through: heavy damage (twice the spear's
 * attack plus 4, and its enchantments), a strong knockback, off whatever it rides. Any other hostile mob in her path
 * is hit too. Her master, maids and her master's pets never are ({@link FriendlyFire}).
 */
public class LancerMode extends TriggerJob {

    public static final String MODE = "Lancer";
    /** Lunge charges started, all lancers: for tests. */
    public static int charges;
    /** Lunge charges that struck their target, all lancers: for tests. */
    public static int strikes;
    /** Ahead of LittleMaidReengaged's melee (6), which shares the move and look mutex. */
    static final int CHARGE_PRIORITY = 5;
    static final double MIN_RANGE = 3.0;
    static final double MAX_RANGE = 10.0;
    /** Ticks with the spear raised before the dash. */
    static final int WINDUP = 10;
    /** Most ticks of dash. */
    static final int DASH = 20;
    /** Her pace on the dash, times her walk. */
    static final double DASH_PACE = 3.0;
    /** Ticks she keeps going after the hit: through, not into. */
    static final int FOLLOW_THROUGH = 3;
    static final float KNOCKBACK = 1.4F;

    public LancerMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.lancer.triggers;
    }

    @Nullable
    @Override
    protected Class<?> triggerClass() {
        return TrickyTrials.spearItem();
    }

    @Override
    public int priority() {
        return 6560;
    }

    /** Her own targeting, as the Fencer's: whoever hurts her or her master, then the nearest hostile. */
    @Override
    protected EntityAITasks targeting(EntityAITasks defaultTargeting) {
        EntityAITasks t = new EntityAITasks(owner.world.profiler);
        t.addTask(1, new EntityAILMHurtByTarget(owner, false));
        t.addTask(2, new EntityAILMNearestAttackableTarget<EntityLivingBase>(owner, EntityLivingBase.class, 0, true));
        return t;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(CHARGE_PRIORITY, new Lunge(this));
    }

    /** She fights: melee on, as a Fencer. */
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

    ItemStack spear() {
        ItemStack s = owner.getHeldItemMainhand();
        Class<?> c = TrickyTrials.spearItem();
        return c != null && c.isInstance(s.getItem()) ? s : ItemStack.EMPTY;
    }

    /** The lunge charge's hit before enchantments: twice the spear's attack (1 + its material's bonus), plus 4. */
    static float power(ItemStack spear) {
        double bonus = 0;
        for (AttributeModifier m : spear.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())) {
            if (m.getOperation() == 0) {
                bonus += m.getAmount();
            }
        }
        return (float) (2 * (1 + bonus) + 4);
    }

    @Nullable
    static SoundEvent sound(String path) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(TrickyTrials.MOD_ID, path));
    }

    /** The lunge charge: raise, dash, run through. */
    static final class Lunge extends EntityAIBase {
        private final LancerMode job;
        private final EntityLittleMaid maid;
        /** The target: LittleMaidReengaged's melee clears hers as this goal takes over from it. */
        @Nullable
        private EntityLivingBase locked;
        private int readyAt;
        private int t;
        private int struckAt = -1;
        private double dirX;
        private double dirZ;
        private final List<Entity> hit = new ArrayList<Entity>();

        Lunge(LancerMode job) {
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

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || !job.working() || job.ticks() < readyAt || !maid.onGround || job.spear().isEmpty()) {
                return false;
            }
            EntityLivingBase t = maid.getAttackTarget();
            if (t == null || !t.isEntityAlive() || FriendlyFire.friend(maid, t)) {
                return false;
            }
            double d = maid.getDistance(t);
            return d >= MIN_RANGE && d <= MAX_RANGE && maid.getEntitySenses().canSee(t);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return job.working() && !job.spear().isEmpty() && t < WINDUP + DASH && (struckAt < 0 || t < struckAt + FOLLOW_THROUGH)
                    && (t <= WINDUP || target() != null || struckAt >= 0);
        }

        @Override
        public boolean isInterruptible() {
            return false;
        }

        @Override
        public void startExecuting() {
            charges++;
            locked = maid.getAttackTarget();
            t = 0;
            struckAt = -1;
            hit.clear();
            maid.getNavigator().clearPath();
            // The spear's own right-click charge: raised, with its sound.
            maid.setActiveHand(EnumHand.MAIN_HAND);
            SoundEvent use = sound("item.spear.use");
            if (use != null) {
                maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, use, SoundCategory.NEUTRAL, 1.0F, 1.0F);
            }
        }

        @Override
        public void resetTask() {
            maid.resetActiveHand();
            maid.getNavigator().clearPath();
            locked = null;
            hit.clear();
            readyAt = job.ticks() + Math.max(1, ModConfig.lancer.chargeCooldown) * 20;
        }

        @Override
        public void updateTask() {
            t++;
            EntityLivingBase target = target();
            if (t <= WINDUP) {
                maid.getNavigator().clearPath();
                if (target != null) {
                    maid.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
                    face(target);
                }
                if (t == WINDUP && target != null) {
                    double dx = target.posX - maid.posX;
                    double dz = target.posZ - maid.posZ;
                    double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
                    dirX = dx / len;
                    dirZ = dz / len;
                    SoundEvent lunge = sound("item.spear.lunge_2");
                    if (lunge != null) {
                        maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, lunge, SoundCategory.NEUTRAL, 1.0F, 1.0F);
                    }
                }
                return;
            }
            // The dash: a sprint at the target, by her own path, until it is struck; then on the way she was going.
            if (target != null && struckAt < 0) {
                double dx = target.posX - maid.posX;
                double dz = target.posZ - maid.posZ;
                double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
                dirX = dx / len;
                dirZ = dz / len;
                maid.getNavigator().tryMoveToEntityLiving(target, DASH_PACE);
                maid.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
            } else {
                maid.getNavigator().tryMoveToXYZ(maid.posX + dirX * 3, maid.posY, maid.posZ + dirZ * 3, DASH_PACE);
            }
            if (maid.world instanceof WorldServer) {
                ((WorldServer) maid.world).spawnParticle(EnumParticleTypes.CLOUD, maid.posX, maid.posY + 0.1, maid.posZ, 1, 0.1, 0.0, 0.1, 0.01);
            }
            AxisAlignedBB reach = maid.getEntityBoundingBox().grow(0.8, 0.3, 0.8).offset(dirX * 1.0, 0, dirZ * 1.0);
            for (EntityLivingBase e : maid.world.getEntitiesWithinAABB(EntityLivingBase.class, reach)) {
                if (e == maid || hit.contains(e) || !e.isEntityAlive() || FriendlyFire.friend(maid, e) || !(e == locked || e instanceof IMob)) {
                    continue;
                }
                strike(e);
            }
        }

        private void face(Entity e) {
            float yaw = (float) (MathHelper.atan2(e.posZ - maid.posZ, e.posX - maid.posX) * (180D / Math.PI)) - 90.0F;
            maid.rotationYaw = yaw;
            maid.renderYawOffset = yaw;
            maid.rotationYawHead = yaw;
        }

        private void strike(EntityLivingBase e) {
            hit.add(e);
            ItemStack spear = job.spear();
            float damage = power(spear) + EnchantmentHelper.getModifierForCreature(spear, e.getCreatureAttribute());
            e.hurtResistantTime = 0;
            boolean hurt = e.attackEntityFrom(new EntityDamageSource("spear", maid), damage);
            if (e.isRiding()) {
                e.dismountRidingEntity();
            }
            e.knockBack(maid, KNOCKBACK, -dirX, -dirZ);
            int fire = EnchantmentHelper.getFireAspectModifier(maid);
            if (hurt && fire > 0) {
                e.setFire(fire * 4);
            }
            if (e == locked) {
                struckAt = t;
                strikes++;
            }
            Maids.swing(maid);
            spear.damageItem(1, maid);
            maid.maidInventory.markDirty();
            SoundEvent sound = sound("item.spear.hit");
            maid.world.playSound(null, e.posX, e.posY, e.posZ, sound != null ? sound : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                    SoundCategory.NEUTRAL, 1.0F, 1.0F);
            if (maid.world instanceof WorldServer) {
                ((WorldServer) maid.world).spawnParticle(EnumParticleTypes.CRIT, e.posX, e.posY + e.height * 0.5, e.posZ, 12, 0.3, 0.3, 0.3, 0.3);
            }
        }
    }
}
