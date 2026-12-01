package com.exiledradio.maidcompanions.lmr;

import net.minecraft.item.Item;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * The items that pick a maid's job. Reflection only, so it works on both layouts:
 *
 * <ul>
 *   <li>FirisPatch 9.x keeps defaults per selector ({@code "Fencer:Sword"}, {@code "Archer:Bow"}) in
 *       {@code ModeTrigger.defaultTrigger}. Each new maid copies them and puts her own saved changes on top, so
 *       adding to the defaults at load complete reaches every maid; a maid's own saved change (an item turned off
 *       for her) still wins.</li>
 *   <li>8.0.1 keeps lists in {@code TriggerSelect}; the default list is the one for a null master.</li>
 * </ul>
 */
public final class Triggers {

    static final String MODE_TRIGGER = "net.blacklab.lmr.entity.littlemaid.trigger.ModeTrigger";

    private Triggers() {
    }

    /**
     * Adds {@code item} to a job's default triggers, leaving an entry already there as it is.
     *
     * @param firis the FirisPatch selector ("Fencer:Sword")
     * @param old   the 8.0.1 list ("Sword")
     * @return the selector or list that holds it now
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String addDefault(String firis, String old, Item item) throws ReflectiveOperationException {
        Class<?> modeTrigger;
        try {
            modeTrigger = Class.forName(MODE_TRIGGER);
        } catch (ClassNotFoundException e) {
            modeTrigger = null;
        }
        if (modeTrigger != null) {
            Field defaults = modeTrigger.getDeclaredField("defaultTrigger");
            defaults.setAccessible(true);
            Method map = modeTrigger.getDeclaredMethod("getTriggerMap", String.class);
            map.setAccessible(true);
            Map<Item, Object> triggers = (Map<Item, Object>) map.invoke(defaults.get(null), firis);
            if (!triggers.containsKey(item)) {
                Class<? extends Enum> status = (Class<? extends Enum>) Class.forName(MODE_TRIGGER + "$Status");
                triggers.put(item, Enum.valueOf(status, "TRIGGER"));
            }
            return firis;
        }
        Class<?> select = Class.forName("net.blacklab.lmr.util.TriggerSelect");
        List<Item> list = (List<Item>) select.getMethod("getuserTriggerList", java.util.UUID.class, String.class)
                .invoke(null, null, old);
        if (!list.contains(item)) {
            list.add(item);
        }
        return old;
    }

    /** Whether this is FirisPatch 9.x, with the plugin API our jobs need. */
    public static boolean isFirisPatch() {
        try {
            Class.forName("net.blacklab.lmr.api.plugin.ILittleMaidPlugin", false, Triggers.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
