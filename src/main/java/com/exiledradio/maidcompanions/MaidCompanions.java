package com.exiledradio.maidcompanions;

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Maid Companions: helpers for LittleMaidReengaged's maids.
 *
 * <p>LittleMaidReengaged is optional: without it this mod logs one line and does nothing. Every class that names a
 * LittleMaidReengaged type lives under {@code lmr} and is reached only through {@link com.exiledradio.maidcompanions.lmr.Hooks},
 * called here with no LittleMaidReengaged type in the call, after checking the mod is loaded. The new jobs are
 * registered by LittleMaidReengaged itself, through its {@code @LittleMaidPlugin} scan.
 */
@Mod(modid = MaidCompanions.MOD_ID, name = "@MOD_NAME@", version = MaidCompanions.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "after:lmreengaged;after:lmlibrary;after:trickytrialsbackport;after:villagerbackport;after:backportcore")
public final class MaidCompanions {

    public static final String MOD_ID = "maidcompanions";
    public static final String VERSION = "@VERSION@";
    public static final String LMR = "lmreengaged";

    public static final Logger LOGGER = LogManager.getLogger("Maid Companions");

    public MaidCompanions() {
        // Before Forge reads (and creates) our config file: whether to bring Tricky Trials' maid settings over.
        ConfigImport.run();
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (Loader.isModLoaded("backportcore")) {
            CoreSettings.register();
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Loader.isModLoaded(LMR)) {
            LOGGER.info("LittleMaidReengaged is not installed: Maid Companions does nothing.");
        }
    }

    /** Load complete: LittleMaidReengaged's own triggers and jobs are registered by now. */
    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        if (Loader.isModLoaded(LMR)) {
            com.exiledradio.maidcompanions.lmr.Hooks.install();
        }
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        String selftest = System.getProperty("maidcompanions.selftest");
        if (selftest != null && !selftest.isEmpty()) {
            try {
                Class.forName("com.exiledradio.maidcompanions.selftest.SelfTestRunner")
                        .getMethod("start", String.class).invoke(null, selftest);
            } catch (ReflectiveOperationException e) {
                LOGGER.error("SELFTEST could not start (built without -Pselftest?)", e);
            }
        }
    }
}
