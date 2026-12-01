package com.exiledradio.maidcompanions;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Loader;

import java.io.File;

/**
 * Brings the maid mace settings over from Tricky Trials Backport, which had them before this mod existed
 * ({@code general.mace.littlemaid} in {@code trickytrialsbackport.cfg}). Once only: when our own config file does not
 * exist yet. A changed value there would otherwise be lost, since a new file starts from our defaults. Its on/off switch
 * is not brought over: turning Tricky Trials' maid mace off is how a 1.1.2 player hands the job to this mod.
 *
 * <p>Runs in the mod constructor and writes the values into a new {@code maidcompanions.cfg}, which Forge then reads
 * as it would any existing file and fills in with everything else. (Setting the fields later would not stick: until the
 * server is up, Forge's config sync reads the file into the fields, not the other way round.)
 */
final class ConfigImport {

    /** Tricky Trials' category; {@code @Config} puts every field under "general". */
    static final String TRICKY = "general.mace.littlemaid";
    /** Ours, from {@link ModConfig#mace}. */
    static final String OURS = "general.mace";

    private ConfigImport() {
    }

    static void run() {
        File dir = Loader.instance().getConfigDir();
        File ours = new File(dir, MaidCompanions.MOD_ID + ".cfg");
        File tricky = new File(dir, "trickytrialsbackport.cfg");
        if (ours.exists() || !tricky.isFile()) {
            return;
        }
        try {
            Configuration old = new Configuration(tricky);
            String name = old.hasCategory(TRICKY) ? TRICKY : "mace.littlemaid";
            if (!old.hasCategory(name)) {
                return;
            }
            ConfigCategory cat = old.getCategory(name);
            Configuration made = new Configuration(ours);
            boolean any = false;
            if (cat.containsKey("smashChance")) {
                int chance = Math.max(0, Math.min(100, cat.get("smashChance").getInt(25)));
                made.get(OURS, "smashChance", 25).set(chance);
                any = true;
            }
            if (cat.containsKey("smashHeight")) {
                double height = Math.max(2.0, Math.min(64.0, cat.get("smashHeight").getDouble(3.0)));
                made.get(OURS, "smashHeight", 3.0).set(height);
                any = true;
            }
            if (any) {
                made.save();
                MaidCompanions.LOGGER.info("Brought the maid mace settings over from Tricky Trials Backport (smash chance {}, height {}).",
                        made.get(OURS, "smashChance", 25).getInt(), made.get(OURS, "smashHeight", 3.0).getDouble());
            }
        } catch (RuntimeException e) {
            MaidCompanions.LOGGER.warn("Could not bring Tricky Trials Backport's maid settings over", e);
        }
    }
}
