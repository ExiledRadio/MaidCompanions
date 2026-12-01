package com.exiledradio.maidcompanions.lmr.combat;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Triggers;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

/**
 * Village & Pillage Backport's crossbow as an archer maid's weapon (moved here from V&P 2.7.6's LittleMaidCompat).
 *
 * <p>Firing needs nothing more here: V&P's crossbow loads at any draw for a fake player, and a maid draws and releases
 * through hers, so her release loads it and her next use fires it.
 */
public final class MaidCrossbow {

    static final ResourceLocation CROSSBOW = new ResourceLocation("villagerbackport", "crossbow");

    private MaidCrossbow() {
    }

    public static void install() {
        Item crossbow = com.exiledradio.maidcompanions.Registries.item(CROSSBOW);
        if (crossbow == null || !ModConfig.crossbow.enabled) {
            return;
        }
        try {
            String list = Triggers.addDefault("Archer:Bow", "Bow", crossbow);
            MaidCompanions.LOGGER.info("Archer maids take the crossbow ({}).", list);
        } catch (ReflectiveOperationException | RuntimeException e) {
            MaidCompanions.LOGGER.warn("Could not add the crossbow to the maids' archer triggers; "
                    + "add \"archer:villagerbackport:crossbow\" to LittleMaidReengaged's Trigger.ItemIds config instead.", e);
        }
    }
}
