package com.exiledradio.maidcompanions.selftest;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

/**
 * Demo helper for play-test instances: the {@code /maiddemo} command. Part of the self-test source set, so it is only in
 * {@code -Pselftest} builds (the "demo" jar), never in a release.
 */
@Mod(modid = "maidcompanionsdemo", name = "Maid Companions Demo", version = "1.0.0",
        acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:maidcompanions;required-after:lmreengaged")
public final class DemoMod {

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new DemoCommand());
    }
}
