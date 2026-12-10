package com.exiledradio.maidcompanions.lmr.combat;

import com.exiledradio.maidcompanions.lmr.jobs.HarpoonerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaidAvatarMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;

/**
 * A maid never hurts or knocks back her friends, whatever weapon hits for her: Tricky Trials' spear charge hits
 * everything along her look, and a thrown trident whatever it meets. Her friends are her master, every maid, and her
 * master's pets.
 *
 * <ul>
 *   <li>Damage from her (or her avatar, or a trident she threw) to a friend is cancelled.</li>
 *   <li>So is knockback.</li>
 *   <li>Her harpoon flies through a friend instead of stopping at them.</li>
 * </ul>
 */
public final class FriendlyFire {

    /** The maid behind {@code e}: the maid herself or her avatar. */
    @Nullable
    public static EntityLittleMaid maidOf(@Nullable Entity e) {
        if (e instanceof EntityLittleMaid) {
            return (EntityLittleMaid) e;
        }
        if (e instanceof EntityLittleMaidAvatarMP) {
            return ((EntityLittleMaidAvatarMP) e).getMaid();
        }
        return null;
    }

    /** Whether {@code maid} must spare {@code e}. */
    public static boolean friend(EntityLittleMaid maid, @Nullable Entity e) {
        if (e == null || e == maid) {
            return false;
        }
        if (e instanceof EntityLittleMaid || e instanceof EntityLittleMaidAvatarMP) {
            return true;
        }
        EntityPlayer master = maid.getMaidMasterEntity();
        if (master != null && e == master) {
            return true;
        }
        if (e instanceof EntityPlayer && maid.isMaidContractOwner((EntityPlayer) e)) {
            return true;
        }
        return e instanceof EntityTameable && master != null && ((EntityTameable) e).getOwner() == master;
    }

    /** Whether this hit comes from a maid onto a friend of hers. */
    static boolean friendlyHit(@Nullable Entity source, Entity victim) {
        EntityLittleMaid maid = maidOf(source);
        return maid != null && !maid.world.isRemote && friend(maid, victim);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(LivingAttackEvent event) {
        if (friendlyHit(event.getSource().getTrueSource(), event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onKnockBack(LivingKnockBackEvent event) {
        if (friendlyHit(event.getAttacker(), event.getEntityLiving())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onImpact(ProjectileImpactEvent event) {
        RayTraceResult hit = event.getRayTraceResult();
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.ENTITY || !(hit.entityHit instanceof EntityLivingBase)
                || !event.getEntity().getTags().contains(HarpoonerMode.HARPOON_TAG)) {
            return;
        }
        Entity shooter = event.getEntity() instanceof net.minecraft.entity.projectile.EntityArrow
                ? ((net.minecraft.entity.projectile.EntityArrow) event.getEntity()).shootingEntity : null;
        if (friendlyHit(shooter, hit.entityHit)) {
            // Through them, as if they weren't there.
            event.setCanceled(true);
        }
    }
}
