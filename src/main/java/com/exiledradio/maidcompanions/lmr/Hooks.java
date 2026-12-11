package com.exiledradio.maidcompanions.lmr;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.lmr.combat.MaidCrossbow;
import com.exiledradio.maidcompanions.lmr.combat.MaidMace;

import net.minecraftforge.common.MinecraftForge;

/**
 * Load complete, with LittleMaidReengaged loaded. The weapon triggers work on FirisPatch 9.x and 8.0.1; everything
 * else needs FirisPatch (its plugin API and its entity's public methods), and is left out on 8.0.1.
 */
public final class Hooks {

    /** The registered handlers, for the self-tests; made only on FirisPatch, whose classes they name. */
    public static PortalFollow follow;
    public static Quartermaster quartermaster;

    private Hooks() {
    }

    public static void install() {
        MaidMace.install();
        MaidCrossbow.install();
        if (!Triggers.isFirisPatch()) {
            MaidCompanions.LOGGER.warn("This LittleMaidReengaged is not FirisPatch 9.x: only the mace and crossbow work. "
                    + "The other helpers need LittleMaidReengaged FirisPatch 9.3.8 with LMLibrary.");
            return;
        }
        follow = new PortalFollow();
        quartermaster = new Quartermaster();
        MinecraftForge.EVENT_BUS.register(follow);
        MinecraftForge.EVENT_BUS.register(quartermaster);
        MinecraftForge.EVENT_BUS.register(new FieldMedic());
        MinecraftForge.EVENT_BUS.register(new InventorySync());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.combat.FriendlyFire());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.jobs.CollectorMode.XpRedirect());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.jobs.SorterMode.Show());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.jobs.PorterMode.Show());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.jobs.HarpoonerMode.Harpoons());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.combat.GuardStance.Events());
        MinecraftForge.EVENT_BUS.register(new com.exiledradio.maidcompanions.lmr.jobs.MinerMode.Events());
        if (net.minecraftforge.fml.common.FMLCommonHandler.instance().getSide().isClient()) {
            com.exiledradio.maidcompanions.lmr.client.MaidLayers.install();
        }
        MaidCompanions.LOGGER.info("Maid helpers ready: portal follow, quartermaster, field medic, collector, porter.");
    }
}
