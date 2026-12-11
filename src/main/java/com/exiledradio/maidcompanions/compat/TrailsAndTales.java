package com.exiledradio.maidcompanions.compat;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Method;

import javax.annotation.Nullable;

/**
 * Trails &amp; Tales Backport's brush and suspicious blocks, by reflection on their public methods only. {@link #ready()}
 * is false without the mod or when a method has moved; the Archaeologist is then not registered.
 */
public final class TrailsAndTales {

    public static final String MOD_ID = "trailsandtalesbackport";
    static final String PKG = "com.exiledradio.trailsandtalesbackport.archaeology.";

    private static boolean looked;
    private static Class<?> brushItem;
    private static Class<?> suspiciousBlock;
    private static Class<?> suspiciousTile;
    private static Method brush;
    private static Method brushSound;

    private TrailsAndTales() {
    }

    public static synchronized boolean ready() {
        if (!looked) {
            looked = true;
            if (Loader.isModLoaded(MOD_ID)) {
                try {
                    ClassLoader cl = TrailsAndTales.class.getClassLoader();
                    brushItem = Class.forName(PKG + "ItemBrush", false, cl);
                    suspiciousBlock = Class.forName(PKG + "BlockSuspicious", false, cl);
                    suspiciousTile = Class.forName(PKG + "TileSuspicious", false, cl);
                    brush = suspiciousTile.getMethod("brush", long.class, EntityPlayer.class, EnumFacing.class);
                    brushSound = suspiciousBlock.getMethod("brushSound");
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MaidCompanions.LOGGER.warn("Trails & Tales Backport's brushing has changed; the Archaeologist is off: {}", e.toString());
                    brush = null;
                }
            }
        }
        return brush != null;
    }

    /** The brush item class, for the trigger: every brush counts. */
    public static Class<?> brushItem() {
        return ready() ? brushItem : null;
    }

    public static boolean isSuspicious(Block block) {
        return ready() && suspiciousBlock.isInstance(block);
    }

    public static boolean isSuspiciousTile(@Nullable TileEntity tile) {
        return ready() && suspiciousTile.isInstance(tile);
    }

    /** One stroke. @return true when this stroke finished the block */
    public static boolean brush(TileEntity tile, long time, EntityPlayer player, EnumFacing face) {
        try {
            return (Boolean) brush.invoke(tile, time, player, face);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Nullable
    public static SoundEvent brushSound(Block block) {
        try {
            return (SoundEvent) brushSound.invoke(block);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
