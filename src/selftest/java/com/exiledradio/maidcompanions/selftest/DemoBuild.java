package com.exiledradio.maidcompanions.selftest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;

/**
 * Builds the demo world: loads every chunk of it (a console command can't place blocks in unloaded chunks), then runs
 * {@code function maid:build}. Run by name only ({@code demobuild}), on the demo world.
 */
final class DemoBuild implements SelfTest {

    @Override
    public String name() {
        return "demobuild";
    }

    /** Loads the chunks the demo uses: x -32..143, z -16..47. */
    static void load(WorldServer world) {
        for (int cx = -2; cx <= 8; cx++) {
            for (int cz = -1; cz <= 2; cz++) {
                world.getChunkProvider().provideChunk(cx, cz);
            }
        }
    }

    @Override
    public void run(Check c) throws Exception {
        MinecraftServer server = c.world.getMinecraftServer();
        if (server.getFunctionManager().getFunction(new ResourceLocation("maid", "build")) == null) {
            c.ok(true, "not the demo world: nothing to build");
            return;
        }
        load(c.world);
        int n = server.getCommandManager().executeCommand(server, "function maid:build");
        c.ok(n > 0, "the build runs");
        c.ok(c.world.getBlockState(new net.minecraft.util.math.BlockPos(108, 4, 10)).getBlock() == net.minecraft.init.Blocks.STONE,
                "the far end is built (the miner's stone)");
    }
}
