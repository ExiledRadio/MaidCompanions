package com.exiledradio.maidcompanions.lmr.combat;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

/**
 * The Guard stance: a shield in her offhand while she has a fighting job (her melee or shooting on: Fencer,
 * Bloodsucker, Archer, Lancer, Harpooner...). A bodyguard: hits from the front land on the shield instead (vanilla's
 * blocking test, the shield wears as a player's does, an axe can knock it aside for 5 seconds); she goes for whoever
 * hurts her master and whatever her master hits; and she drops a target that has taken her more than
 * {@code guard.leash} blocks from her master, so she comes back.
 */
public final class GuardStance {

    /** Offhand: LittleMaidReengaged's inventory slot after the hand slot. */
    public static final int OFFHAND_SLOT = 23;
    static final int AXE_DISABLE_TICKS = 100;
    static final double CALL_RANGE = 16;

    /** Until when (world time) an axe has knocked her shield aside. */
    private static final Map<EntityLittleMaid, Long> disabled = new WeakHashMap<EntityLittleMaid, Long>();

    private GuardStance() {
    }

    public static ItemStack shield(EntityLittleMaid maid) {
        ItemStack s = maid.maidInventory.getStackInSlot(OFFHAND_SLOT);
        return !s.isEmpty() && s.getItem().isShield(s, maid) ? s : ItemStack.EMPTY;
    }

    /** Whether she stands guard: the stance on, a shield in her offhand, contracted, not waiting, a fighting job. */
    public static boolean guarding(EntityLittleMaid maid) {
        return ModConfig.guard.enabled && maid.isEntityAlive() && maid.isContractEX() && !maid.isMaidWait()
                && (maid.aiAttack.getEnable() || maid.aiShooting.getEnable()) && !shield(maid).isEmpty();
    }

    /** Vanilla's shield test ({@code EntityLivingBase.canBlockDamageSource}): blockable, from in front of her. */
    static boolean blocks(EntityLittleMaid maid, DamageSource source) {
        if (source.isUnblockable()) {
            return false;
        }
        Vec3d from = source.getDamageLocation();
        if (from == null) {
            return false;
        }
        Vec3d look = maid.getLook(1.0F);
        Vec3d to = from.subtractReverse(new Vec3d(maid.posX, maid.posY, maid.posZ)).normalize();
        to = new Vec3d(to.x, 0.0D, to.z);
        return to.dotProduct(look) < 0.0D;
    }

    /** Whether her shield is knocked aside now. */
    public static boolean disabled(EntityLittleMaid maid) {
        Long until = disabled.get(maid);
        return until != null && maid.world.getTotalWorldTime() < until;
    }

    /** Takes the hit on the shield: wear as a player's, a sound, the attacker pushed back. */
    static void block(EntityLittleMaid maid, DamageSource source, float amount) {
        ItemStack shield = shield(maid);
        if (amount >= 3.0F) {
            int wear = 1 + MathHelper.floor(amount);
            shield.damageItem(wear, maid);
            if (shield.isEmpty()) {
                maid.maidInventory.setInventorySlotContents(OFFHAND_SLOT, ItemStack.EMPTY);
                maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.NEUTRAL, 0.8F,
                        0.8F + maid.world.rand.nextFloat() * 0.4F);
            }
            maid.maidInventory.markDirty();
        }
        maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.NEUTRAL, 1.0F,
                0.8F + maid.world.rand.nextFloat() * 0.4F);
        Entity direct = source.getImmediateSource();
        if (direct instanceof EntityLivingBase && !source.isProjectile()) {
            EntityLivingBase attacker = (EntityLivingBase) direct;
            attacker.knockBack(maid, 0.5F, maid.posX - attacker.posX, maid.posZ - attacker.posZ);
            // An axe can knock the shield aside, as it can a player's.
            if (attacker.getHeldItemMainhand().getItem() instanceof ItemAxe && maid.world.rand.nextFloat() < 0.25F) {
                disabled.put(maid, maid.world.getTotalWorldTime() + AXE_DISABLE_TICKS);
                maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.NEUTRAL, 0.8F,
                        0.8F + maid.world.rand.nextFloat() * 0.4F);
            }
        }
    }

    /** Whether {@code e} is someone she must not turn on: her master, or one of her master's maids. */
    static boolean friendly(EntityLittleMaid maid, @Nullable Entity e, EntityPlayer master) {
        if (e == null || e == maid || e == master) {
            return true;
        }
        return e instanceof EntityLittleMaid && ((EntityLittleMaid) e).isMaidContractOwner(master);
    }

    /** Points her master's guards at {@code foe}. */
    static void call(EntityPlayer master, Entity foe) {
        if (!(foe instanceof EntityLivingBase) || !foe.isEntityAlive()) {
            return;
        }
        for (EntityLittleMaid maid : master.world.getEntitiesWithinAABB(EntityLittleMaid.class, master.getEntityBoundingBox().grow(CALL_RANGE))) {
            if (maid.isMaidContractOwner(master) && guarding(maid) && !friendly(maid, foe, master)
                    && foe.getDistanceSq(master) <= ModConfig.guard.leash * ModConfig.guard.leash * 4) {
                maid.setAttackTarget((EntityLivingBase) foe);
            }
        }
    }

    public static final class Events {
        @SubscribeEvent(priority = EventPriority.HIGH)
        public void onAttack(LivingAttackEvent event) {
            EntityLivingBase hurt = event.getEntityLiving();
            if (hurt.world.isRemote) {
                return;
            }
            if (hurt instanceof EntityLittleMaid) {
                EntityLittleMaid maid = (EntityLittleMaid) hurt;
                if (guarding(maid) && !disabled(maid) && blocks(maid, event.getSource())) {
                    event.setCanceled(true);
                    block(maid, event.getSource(), event.getAmount());
                }
            } else if (hurt instanceof EntityPlayer) {
                call((EntityPlayer) hurt, event.getSource().getTrueSource());
            }
        }

        @SubscribeEvent
        public void onMasterHits(AttackEntityEvent event) {
            if (!event.getEntityPlayer().world.isRemote) {
                call(event.getEntityPlayer(), event.getTarget());
            }
        }
    }

    /** Added to every maid: while she guards, a target that has drawn her past the leash is dropped. */
    public static final class Leash extends EntityAIBase {
        private final EntityLittleMaid maid;

        public Leash(EntityLittleMaid maid) {
            this.maid = maid;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || maid.isFreedom() || !guarding(maid)) {
                return false;
            }
            EntityPlayer master = maid.getMaidMasterEntity();
            EntityLivingBase target = maid.getAttackTarget();
            double leash = ModConfig.guard.leash;
            return master != null && Maids.following(maid, master) && target != null
                    && (maid.getDistanceSq(master) > leash * leash || target.getDistanceSq(master) > leash * leash * 4);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return false;
        }

        @Override
        public void startExecuting() {
            maid.setAttackTarget(null);
            maid.getNavigator().clearPath();
        }
    }
}
