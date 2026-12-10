package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.compat.TrailsAndTales;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * The Archaeologist job (Trails &amp; Tales Backport): a brush in her hand. She finds suspicious sand and gravel near her,
 * stands by it and brushes it as a player does, a stroke every 10 ticks, from the side facing her. What it held drops,
 * and she takes it. Each finished block wears the brush.
 */
public class ArchaeologistMode extends TriggerJob {

    public static final String MODE = "Archaeologist";

    public ArchaeologistMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.archaeologist.triggers;
    }

    @Nullable
    @Override
    protected Class<?> triggerClass() {
        return TrailsAndTales.brushItem();
    }

    @Override
    public int priority() {
        return 6540;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(27, new Brush(this));
    }

    /** The side of the block facing her. */
    static EnumFacing face(EntityLittleMaid maid, BlockPos pos) {
        double dx = maid.posX - (pos.getX() + 0.5);
        double dy = maid.posY + maid.getEyeHeight() - (pos.getY() + 0.5);
        double dz = maid.posZ - (pos.getZ() + 0.5);
        return EnumFacing.getFacingFromVector((float) dx, (float) dy, (float) dz);
    }

    /**
     * One stroke on the suspicious block at {@code pos}, as the brush item does (it keeps its own 10-tick pace and
     * ignores strokes in between).
     *
     * @return true when the block is done (brushed out, or no longer suspicious)
     */
    public static boolean stroke(EntityLittleMaid maid, BlockPos pos) {
        World world = maid.world;
        IBlockState state = world.getBlockState(pos);
        TileEntity tile = world.getTileEntity(pos);
        if (!TrailsAndTales.isSuspicious(state.getBlock()) || !TrailsAndTales.isSuspiciousTile(tile)) {
            return true;
        }
        if (maid.ticksExisted % 10 == 0) {
            if (!Work.mayUse(maid, pos, face(maid, pos))) {
                return true;
            }
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
            SoundEvent sound = TrailsAndTales.brushSound(state.getBlock());
            if (sound != null) {
                world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
        }
        boolean done = TrailsAndTales.brush(tile, world.getTotalWorldTime(), maid.maidAvatar, face(maid, pos));
        if (done) {
            Work.gather(maid, pos);
            ItemStack brush = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
            if (!brush.isEmpty()) {
                brush.damageItem(1, maid);
                maid.maidInventory.markDirty();
            }
            maid.addMaidExperience(2.0F);
        }
        return done;
    }

    static final class Brush extends BlockWorkAI {
        private final ArchaeologistMode job;

        Brush(ArchaeologistMode job) {
            super(job.owner);
            this.job = job;
        }

        @Override
        protected boolean active() {
            return job.working();
        }

        @Override
        protected int radius() {
            return ModConfig.archaeologist.range;
        }

        @Override
        protected int down() {
            return 4;
        }

        @Override
        protected int up() {
            return 4;
        }

        @Override
        protected double reachSq() {
            return 3.0 * 3.0;
        }

        @Override
        protected Iterable<BlockPos> candidates() {
            return tilesAround();
        }

        @Override
        protected boolean wanted(World world, BlockPos pos, IBlockState state) {
            Block block = state.getBlock();
            return TrailsAndTales.isSuspicious(block);
        }

        @Override
        protected boolean work(BlockPos pos) {
            return stroke(maid, pos);
        }
    }
}
