package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.FarmerHarvest;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStem;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * The Farmer's extra harvests: ripe cocoa and nether wart are picked and replanted, a melon from a stem is taken and
 * a placed pumpkin is not, sweet berries and glow berries are picked (when their mods are there), a protection mod
 * that refuses the break is obeyed, and left to her own AI a farmer walks to ripe wart and harvests it while a maid
 * with another job does not.
 */
final class HarvesterSelfTest implements SelfTest {

    @Override
    public String name() {
        return "harvester";
    }

    /** Cancels every break by a maid's avatar, as a claim mod would. */
    public static final class Refuse {
        @SubscribeEvent
        public void onBreak(BlockEvent.BreakEvent event) {
            event.setCanceled(true);
        }
    }

    private static int count(EntityLittleMaid maid, Item item, int meta) {
        int n = 0;
        for (int i = 0; i < 18; i++) {
            ItemStack s = maid.maidInventory.getStackInSlot(i);
            if (s.getItem() == item && (meta < 0 || s.getMetadata() == meta)) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static Block block(String id) {
        ResourceLocation rl = new ResourceLocation(id);
        return ForgeRegistries.BLOCKS.containsKey(rl) ? ForgeRegistries.BLOCKS.getValue(rl) : null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState with(IBlockState state, String name, Comparable value) {
        for (IProperty p : state.getPropertyKeys()) {
            if (p.getName().equals(name)) {
                return state.withProperty(p, value);
            }
        }
        return state;
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "harvester", area.add(10, 0, 10));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.IRON_HOE), 40);
            c.eq(FarmerHarvest.FARMER, maid.getMaidModeString(), "a hoe makes her a farmer");

            // Cocoa on a jungle log: the pod faces the log.
            BlockPos log = area.add(12, 0, 12);
            BlockPos pod = log.east();
            c.world.setBlockState(log, Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.JUNGLE), 2);
            c.world.setBlockState(pod, Blocks.COCOA.getDefaultState().withProperty(BlockCocoa.FACING, EnumFacing.WEST)
                    .withProperty(BlockCocoa.AGE, 1), 2);
            c.ok(!FarmerHarvest.ripe(c.world, pod, c.world.getBlockState(pod)), "an unripe pod is left");
            c.world.setBlockState(pod, c.world.getBlockState(pod).withProperty(BlockCocoa.AGE, 2), 2);
            c.ok(FarmerHarvest.harvest(maid, pod), "a ripe pod is harvested");
            IBlockState after = c.world.getBlockState(pod);
            c.ok(after.getBlock() == Blocks.COCOA && after.getValue(BlockCocoa.AGE) == 0
                    && after.getValue(BlockCocoa.FACING) == EnumFacing.WEST, "and replanted on its log (" + after + ")");
            c.eq(2, count(maid, Items.DYE, 3), "she keeps 2 of its 3 beans");

            // Nether wart on soul sand.
            BlockPos wart = area.add(6, 0, 12);
            c.world.setBlockState(wart.down(), Blocks.SOUL_SAND.getDefaultState(), 2);
            c.world.setBlockState(wart, Blocks.NETHER_WART.getDefaultState().withProperty(BlockNetherWart.AGE, 3), 2);
            c.ok(FarmerHarvest.harvest(maid, wart), "ripe nether wart is harvested");
            after = c.world.getBlockState(wart);
            c.ok(after.getBlock() == Blocks.NETHER_WART && after.getValue(BlockNetherWart.AGE) == 0, "and replanted");
            int warts = count(maid, Items.NETHER_WART, -1);
            c.ok(warts >= 1 && warts <= 3, "she keeps all it dropped but one (" + warts + ")");

            // A melon its stem points at, and a pumpkin someone placed.
            BlockPos stem = area.add(14, 0, 6);
            c.world.setBlockState(stem.down(), Blocks.FARMLAND.getDefaultState(), 2);
            c.world.setBlockState(stem, Blocks.MELON_STEM.getDefaultState().withProperty(BlockStem.AGE, 7), 2);
            BlockPos melon = stem.east();
            c.world.setBlockState(melon, Blocks.MELON_BLOCK.getDefaultState(), 2);
            BlockPos pumpkin = area.add(4, 0, 4);
            c.world.setBlockState(pumpkin, Blocks.PUMPKIN.getDefaultState(), 2);
            c.ok(!FarmerHarvest.ripe(c.world, pumpkin, c.world.getBlockState(pumpkin)), "a placed pumpkin is left alone");
            c.ok(FarmerHarvest.harvest(maid, melon), "a melon from a stem is harvested");
            c.ok(c.world.isAirBlock(melon), "the melon is gone");
            c.ok(c.world.getBlockState(stem).getBlock() == Blocks.MELON_STEM, "the stem stays");
            c.ok(count(maid, Items.MELON, -1) >= 3, "she has the slices (" + count(maid, Items.MELON, -1) + ")");

            // A claim mod that refuses the break.
            c.world.setBlockState(wart, Blocks.NETHER_WART.getDefaultState().withProperty(BlockNetherWart.AGE, 3), 2);
            Refuse refuse = new Refuse();
            MinecraftForge.EVENT_BUS.register(refuse);
            try {
                c.ok(!FarmerHarvest.harvest(maid, wart), "a refused break is not harvested");
                c.eq(3, c.world.getBlockState(wart).getValue(BlockNetherWart.AGE), "and the wart stays ripe");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(refuse);
            }

            // Picked plants: sweet berries (Village & Pillage) and glow berries (Caves & Cliffs).
            Block bush = block("villagerbackport:sweet_berry_bush");
            if (bush != null) {
                BlockPos at = area.add(10, 0, 4);
                c.world.setBlockState(at.down(), Blocks.GRASS.getDefaultState(), 2);
                c.world.setBlockState(at, with(bush.getDefaultState(), "age", 1), 2);
                c.ok(!FarmerHarvest.ripe(c.world, at, c.world.getBlockState(at)), "a young berry bush is left");
                c.world.setBlockState(at, with(bush.getDefaultState(), "age", 3), 2);
                c.ok(FarmerHarvest.harvest(maid, at), "a ripe berry bush is picked");
                c.eq(1, c.world.getBlockState(at).getValue((net.minecraft.block.properties.PropertyInteger)
                        bush.getBlockState().getProperty("age")), "the bush goes back to age 1");
                Item berries = ForgeRegistries.ITEMS.getValue(new ResourceLocation("villagerbackport:sweet_berries"));
                c.ok(count(maid, berries, -1) >= 2, "she has the berries (" + count(maid, berries, -1) + ")");
            } else {
                c.ok(true, "Village & Pillage not installed: sweet berries skipped");
            }
            Block vines = block("cavesandcliffsbackport:cave_vines");
            if (vines != null) {
                BlockPos at = area.add(4, 2, 10);
                c.world.setBlockState(at.up(), Blocks.STONE.getDefaultState(), 2);
                c.world.setBlockState(at, with(vines.getDefaultState(), "berries", Boolean.TRUE), 2);
                c.ok(FarmerHarvest.harvest(maid, at), "glow berries are picked");
                c.eq(Boolean.FALSE, c.world.getBlockState(at).getValue((net.minecraft.block.properties.PropertyBool)
                        vines.getBlockState().getProperty("berries")), "the vine stays, without berries");
                Item glow = ForgeRegistries.ITEMS.getValue(new ResourceLocation("cavesandcliffsbackport:glow_berries"));
                c.eq(1, count(maid, glow, -1), "she has the glow berry");
            } else {
                c.ok(true, "Caves & Cliffs not installed: glow berries skipped");
            }

            // On her own AI: ripe wart a few blocks off.
            c.world.setBlockState(wart, Blocks.NETHER_WART.getDefaultState().withProperty(BlockNetherWart.AGE, 3), 2);
            for (int t = 0; t < 400 && c.world.getBlockState(wart).getValue(BlockNetherWart.AGE) == 3; t++) {
                maid.onUpdate();
            }
            Kit.log("harvester AI: maid at {}, wart {}", maid.getPosition(), c.world.getBlockState(wart));
            c.eq(0, c.world.getBlockState(wart).getValue(BlockNetherWart.AGE), "left to herself, she walks to the ripe wart and harvests it");
            maid.setDead();

            // A maid with another job leaves it.
            EntityLittleMaid other = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(other, new ItemStack(Blocks.HOPPER), 40);
            c.world.setBlockState(wart, Blocks.NETHER_WART.getDefaultState().withProperty(BlockNetherWart.AGE, 3), 2);
            Kit.tick(other, 200);
            c.eq(3, c.world.getBlockState(wart).getValue(BlockNetherWart.AGE), "a collector maid leaves ripe wart alone");
            other.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
