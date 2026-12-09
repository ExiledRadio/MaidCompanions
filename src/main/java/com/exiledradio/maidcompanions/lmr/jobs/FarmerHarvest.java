package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockStem;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

/**
 * LittleMaidReengaged's Farmer (a hoe) only tills, sows and reaps {@code BlockCrops}. This teaches her the rest:
 *
 * <ul>
 *   <li>ripe cocoa and nether wart, replanted with one of what they drop;</li>
 *   <li>melons and pumpkins grown from a stem (the stem stays);</li>
 *   <li>picked plants, which are right-clicked as a player picks them: Village &amp; Pillage's sweet berry bush, Caves
 *       &amp; Cliffs' glow berry vines, and any other block on {@code harvester.pickBlocks}. Ripe means a "berries"
 *       property that is true, or an "age" property at its top or one below.</li>
 * </ul>
 *
 * Her finds go into her inventory, from where LittleMaidReengaged's porter (or ours) stores them.
 */
public final class FarmerHarvest extends BlockWorkAI {

    /** LittleMaidReengaged's Farmer job. */
    public static final String FARMER = "Farmer";

    private static Set<Block> pickBlocks;

    public FarmerHarvest(EntityLittleMaid maid) {
        super(maid);
    }

    @Override
    protected boolean active() {
        return ModConfig.harvester.enabled && FARMER.equals(maid.getMaidModeString());
    }

    @Override
    protected int radius() {
        return ModConfig.harvester.range;
    }

    @Override
    protected boolean wanted(World world, BlockPos pos, IBlockState state) {
        return ripe(world, pos, state);
    }

    @Override
    protected boolean work(BlockPos pos) {
        harvest(maid, pos);
        return true;
    }

    /** Whether this block is one she harvests, and ready. */
    public static boolean ripe(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();
        if (block instanceof BlockCocoa) {
            return ModConfig.harvester.cocoa && state.getValue(BlockCocoa.AGE) >= 2;
        }
        if (block instanceof BlockNetherWart) {
            return ModConfig.harvester.netherWart && state.getValue(BlockNetherWart.AGE) >= 3;
        }
        if (block == Blocks.MELON_BLOCK || block == Blocks.PUMPKIN) {
            return ModConfig.harvester.melonsAndPumpkins && fromStem(world, pos, block);
        }
        if (pickBlocks().contains(block)) {
            return pickable(state);
        }
        return false;
    }

    /** A melon or pumpkin a stem next to it points at: grown, not placed. */
    static boolean fromStem(World world, BlockPos pos, Block fruit) {
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            BlockPos at = pos.offset(side);
            IBlockState s = world.getBlockState(at);
            if (s.getBlock() instanceof BlockStem) {
                IBlockState actual = s.getActualState(world, at);
                if (actual.getValue(BlockStem.FACING) == side.getOpposite()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Ripe by its properties: berries=true, or age at its top or one below. */
    static boolean pickable(IBlockState state) {
        for (IProperty<?> p : state.getPropertyKeys()) {
            if (p instanceof PropertyBool && "berries".equals(p.getName())) {
                return state.getValue((PropertyBool) p);
            }
        }
        for (IProperty<?> p : state.getPropertyKeys()) {
            if (p instanceof PropertyInteger && "age".equals(p.getName())) {
                int max = 0;
                for (Integer v : ((PropertyInteger) p).getAllowedValues()) {
                    max = Math.max(max, v);
                }
                return state.getValue((PropertyInteger) p) >= max - 1;
            }
        }
        return false;
    }

    /** Harvests and replants the block at {@code pos}. @return whether anything was harvested */
    public static boolean harvest(EntityLittleMaid maid, BlockPos pos) {
        World world = maid.world;
        IBlockState state = world.getBlockState(pos);
        if (!ripe(world, pos, state)) {
            return false;
        }
        Block block = state.getBlock();
        if (pickBlocks().contains(block)) {
            boolean did = Work.use(maid, pos, state, EnumFacing.UP);
            Work.gather(maid, pos);
            return did;
        }
        if (!Work.mayBreak(maid, pos, state)) {
            return false;
        }
        NonNullList<ItemStack> drops = NonNullList.create();
        block.getDrops(drops, world, pos, state, 0);
        IBlockState after;
        Item seed;
        if (block instanceof BlockCocoa) {
            after = state.withProperty(BlockCocoa.AGE, 0);
            seed = Items.DYE;
        } else if (block instanceof BlockNetherWart) {
            after = state.withProperty(BlockNetherWart.AGE, 0);
            seed = Items.NETHER_WART;
        } else {
            after = Blocks.AIR.getDefaultState();
            seed = null;
        }
        if (seed != null) {
            // The replant costs one of what it dropped.
            for (ItemStack drop : drops) {
                if (drop.getItem() == seed && (seed != Items.DYE || drop.getMetadata() == 3)) {
                    drop.shrink(1);
                    break;
                }
            }
        }
        world.playEvent(2001, pos, Block.getStateId(state));
        world.setBlockState(pos, after, 3);
        for (ItemStack drop : drops) {
            Work.give(maid, drop);
        }
        maid.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        maid.addMaidExperience(0.5F);
        return true;
    }

    static Set<Block> pickBlocks() {
        if (pickBlocks == null) {
            Set<Block> set = new HashSet<Block>();
            for (String id : ModConfig.harvester.pickBlocks) {
                ResourceLocation rl = new ResourceLocation(id.trim());
                if (net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.containsKey(rl)) {
                    set.add(net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.getValue(rl));
                }
            }
            pickBlocks = set;
        }
        return pickBlocks;
    }
}
