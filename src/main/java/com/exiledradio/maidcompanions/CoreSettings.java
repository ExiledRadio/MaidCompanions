package com.exiledradio.maidcompanions;

/**
 * With Backport Core installed, our settings join its settings screen (Core's {@code BackportSettings.register}).
 * Without it, Forge's own config screen for {@code @Config} mods is used. Reflection only: Core is never required.
 */
final class CoreSettings {

    private CoreSettings() {
    }

    static void register() {
        try {
            Class.forName("com.exiledradio.backportcore.settings.BackportSettings")
                    .getMethod("register", String.class, Class[].class)
                    .invoke(null, MaidCompanions.MOD_ID, new Class<?>[] {ModConfig.class});
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            MaidCompanions.LOGGER.info("Backport Core's settings screen is not available; using Forge's config screen. ({})", e.toString());
        }
    }
}
