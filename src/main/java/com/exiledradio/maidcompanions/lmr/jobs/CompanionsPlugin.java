package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.ModConfig;

import net.blacklab.lmr.api.plugin.ILittleMaidPlugin;
import net.blacklab.lmr.api.plugin.LittleMaidPlugin;
import net.blacklab.lmr.util.manager.MaidModeManager;

/**
 * Our entry in LittleMaidReengaged FirisPatch's plugin API. It finds this class by its annotation (FML's ASM table) in
 * its own pre-init and calls it in its init, so it is loaded only when LittleMaidReengaged is.
 */
@LittleMaidPlugin(modid = MaidCompanions.MOD_ID)
public class CompanionsPlugin implements ILittleMaidPlugin {

    @Override
    public void registerLittleMaidMode(MaidModeManager manager) {
        manager.register(CompanionHooks.class);
        if (ModConfig.collector.enabled) {
            manager.register(CollectorMode.class);
        }
        if (ModConfig.rancher.enabled) {
            manager.register(RancherMode.class);
        }
        if (ModConfig.sorter.enabled) {
            manager.register(SorterMode.class);
        }
        if (ModConfig.miner.enabled) {
            manager.register(MinerMode.class);
        }
        if (ModConfig.porter.job) {
            manager.register(PorterMode.class);
        }
        if (ModConfig.merchant.enabled) {
            manager.register(MerchantMode.class);
        }
        // Optional mods: a job whose mod is missing is not registered, so no item picks it.
        if (ModConfig.beekeeper.enabled && com.exiledradio.maidcompanions.compat.BuzzyBees.ready()) {
            manager.register(BeekeeperMode.class);
        }
        if (ModConfig.archaeologist.enabled && com.exiledradio.maidcompanions.compat.TrailsAndTales.ready()) {
            manager.register(ArchaeologistMode.class);
        }
        if (ModConfig.lancer.enabled && com.exiledradio.maidcompanions.compat.TrickyTrials.spearsReady()) {
            manager.register(LancerMode.class);
        }
        if (ModConfig.harpooner.enabled && com.exiledradio.maidcompanions.compat.UpdateAquatic.tridentsReady()) {
            manager.register(HarpoonerMode.class);
        }
    }
}
