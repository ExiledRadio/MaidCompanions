package com.exiledradio.maidcompanions.compat;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import javax.annotation.Nullable;

/**
 * Update Aquatic Backport's trident, by reflection on its public classes only: the {@code ItemTrident} class and the
 * thrown {@code EntityTrident(World, EntityLivingBase, ItemStack)}, as its drowned throw it. {@link #tridentsReady()}
 * is false without the mod or when they have moved; the Harpooner is then not registered.
 */
public final class UpdateAquatic {

    public static final String MOD_ID = "updateaquaticbackport";
    static final String PKG = "com.exiledradio.updateaquaticbackport.";

    private static boolean looked;
    private static Class<?> tridentItem;
    private static Constructor<?> thrown;
    private static Method isInGround;

    private UpdateAquatic() {
    }

    public static synchronized boolean tridentsReady() {
        if (!looked) {
            looked = true;
            if (Loader.isModLoaded(MOD_ID)) {
                try {
                    ClassLoader cl = UpdateAquatic.class.getClassLoader();
                    tridentItem = Class.forName(PKG + "trident.ItemTrident", false, cl);
                    thrown = Class.forName(PKG + "trident.EntityTrident", false, cl)
                            .getConstructor(World.class, EntityLivingBase.class, ItemStack.class);
                    isInGround = thrown.getDeclaringClass().getMethod("isInGround");
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MaidCompanions.LOGGER.warn("Update Aquatic Backport's trident has changed; the Harpooner is off: {}", e.toString());
                    thrown = null;
                }
            }
        }
        return thrown != null;
    }

    /** The trident item class, for the trigger. */
    @Nullable
    public static Class<?> tridentItem() {
        return tridentsReady() ? tridentItem : null;
    }

    /** Whether a thrown trident has landed. */
    public static boolean inGround(EntityArrow trident) {
        try {
            return (Boolean) isInGround.invoke(trident);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    /** A thrown trident of {@code stack}, shot by {@code thrower}; not yet aimed or spawned. */
    public static EntityArrow thrown(World world, EntityLivingBase thrower, ItemStack stack) {
        try {
            return (EntityArrow) thrown.newInstance(world, thrower, stack);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Update Aquatic trident", e);
        }
    }
}
