package com.exiledradio.maidcompanions.compat;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Constructor;

import javax.annotation.Nullable;

/**
 * Tricky Trials Backport's spears, by reflection on their public classes only: the {@code ItemSpear} class and the
 * mobs' own spear goal, {@code EntityAISpearUse} (1.21.11's {@code SpearUseGoal}). {@link #spearsReady()} is false
 * without the mod or when they have moved; the Lancer is then not registered.
 */
public final class TrickyTrials {

    public static final String MOD_ID = "trickytrialsbackport";
    static final String PKG = "com.exiledradio.trickytrialsbackport.";

    private static boolean looked;
    private static Class<?> spearItem;
    private static Constructor<?> spearGoal;

    private TrickyTrials() {
    }

    public static synchronized boolean spearsReady() {
        if (!looked) {
            looked = true;
            if (Loader.isModLoaded(MOD_ID)) {
                try {
                    ClassLoader cl = TrickyTrials.class.getClassLoader();
                    spearItem = Class.forName(PKG + "spear.ItemSpear", false, cl);
                    spearGoal = Class.forName(PKG + "spear.EntityAISpearUse", false, cl)
                            .getConstructor(EntityCreature.class, double.class, double.class, float.class, float.class);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MaidCompanions.LOGGER.warn("Tricky Trials Backport's spears have changed; the Lancer is off: {}", e.toString());
                    spearGoal = null;
                }
            }
        }
        return spearGoal != null;
    }

    /** The spear item class, for the trigger: every spear counts. */
    @Nullable
    public static Class<?> spearItem() {
        return spearsReady() ? spearItem : null;
    }

    /** Tricky Trials' own spear goal for this creature, set as its zombies use it: charge, hit, back off, again. */
    public static EntityAIBase spearGoal(EntityCreature mob) {
        try {
            return (EntityAIBase) spearGoal.newInstance(mob, 1.0D, 1.0D, 10.0F, 2.0F);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tricky Trials spear goal", e);
        }
    }
}
