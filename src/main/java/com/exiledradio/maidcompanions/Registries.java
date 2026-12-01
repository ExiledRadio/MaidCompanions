package com.exiledradio.maidcompanions;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import javax.annotation.Nullable;

/** Registry lookups that say "not there" as null, never as air. */
public final class Registries {

    private Registries() {
    }

    @Nullable
    public static Item item(ResourceLocation id) {
        if (!ForgeRegistries.ITEMS.containsKey(id)) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(id);
        return item == null || item == Items.AIR ? null : item;
    }

    @Nullable
    public static Item item(String id) {
        String[] p = id.trim().split(":");
        return p.length < 2 ? null : item(new ResourceLocation(p[0], p[1]));
    }
}
