package com.exiledradio.maidcompanions.compat;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Method;

/**
 * Buzzy Bees Backport's hives, by reflection on their public methods only: no compile link, so this mod runs without
 * it. {@link #ready()} is false when the mod is missing or a method has moved; the Beekeeper is then not registered.
 */
public final class BuzzyBees {

    public static final String MOD_ID = "buzzybeesbackport";
    static final String PKG = "com.exiledradio.buzzybeesbackport.";

    private static boolean looked;
    private static Class<?> hiveBlock;
    private static Method honeyLevel;
    private static Method dropHoneycomb;
    private static Method resetHoney;
    private static Method takeHoney;
    private static Object emergency;
    private static Method isSmokey;

    private BuzzyBees() {
    }

    public static synchronized boolean ready() {
        if (!looked) {
            looked = true;
            if (Loader.isModLoaded(MOD_ID)) {
                try {
                    ClassLoader cl = BuzzyBees.class.getClassLoader();
                    hiveBlock = Class.forName(PKG + "bee.BlockBeehive", false, cl);
                    Class<?> tile = Class.forName(PKG + "bee.TileEntityBeehive", false, cl);
                    @SuppressWarnings({"unchecked", "rawtypes"})
                    Class<? extends Enum> release = (Class<? extends Enum>) Class.forName(PKG + "bee.TileEntityBeehive$Release", false, cl);
                    honeyLevel = hiveBlock.getMethod("honeyLevel", IBlockAccess.class, BlockPos.class);
                    dropHoneycomb = hiveBlock.getMethod("dropHoneycomb", World.class, BlockPos.class);
                    resetHoney = hiveBlock.getMethod("resetHoney", World.class, BlockPos.class);
                    takeHoney = hiveBlock.getMethod("takeHoney", World.class, IBlockState.class, BlockPos.class, EntityPlayer.class, release);
                    @SuppressWarnings("unchecked")
                    Object e = Enum.valueOf(release, "EMERGENCY");
                    emergency = e;
                    isSmokey = Class.forName(PKG + "api.BeeSmoke", false, cl).getMethod("isSmokey", World.class, BlockPos.class);
                    tile.getName();
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MaidCompanions.LOGGER.warn("Buzzy Bees Backport's hives have changed; the Beekeeper is off: {}", e.toString());
                    hiveBlock = null;
                }
            }
        }
        return hiveBlock != null;
    }

    public static boolean isHive(Block block) {
        return ready() && hiveBlock.isInstance(block);
    }

    /** 0-5; 0 when it is not a hive. */
    public static int honeyLevel(World world, BlockPos pos) {
        return (Integer) call(honeyLevel, null, world, pos);
    }

    /** Smoke from a campfire below: the bees stay calm. */
    public static boolean smoked(World world, BlockPos pos) {
        return (Boolean) call(isSmokey, null, world, pos);
    }

    public static void dropHoneycomb(World world, BlockPos pos) {
        call(dropHoneycomb, null, world, pos);
    }

    /** The honey is taken: a smoked hive just empties; otherwise the bees come out, angry at nobody. */
    public static void emptied(World world, IBlockState state, BlockPos pos, boolean smoked) {
        if (smoked) {
            call(resetHoney, null, world, pos);
        } else {
            call(takeHoney, null, world, state, pos, null, emergency);
        }
    }

    private static Object call(Method m, Object on, Object... args) {
        try {
            return m.invoke(on, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
