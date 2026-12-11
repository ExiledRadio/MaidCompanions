package com.exiledradio.maidcompanions.lmr.jobs;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

/**
 * What a working maid may touch and how her finds reach her. Her block work goes through her avatar, the fake player
 * she acts as, so claim and protection mods see it and can say no.
 */
public final class Work {

    /** While following, she works only this close to her master. */
    public static final double NEAR_MASTER = 8.0;

    private Work() {
    }

    /**
     * Her work area: on her own (freedom), around her home as LittleMaidReengaged sets it; following, near her master.
     */
    public static boolean allowed(EntityLittleMaid maid, BlockPos pos) {
        if (maid.isFreedom()) {
            return maid.isWithinHomeDistanceFromPosition(pos);
        }
        EntityPlayer master = maid.getMaidMasterEntity();
        return master != null && master.world == maid.world
                && master.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= NEAR_MASTER * NEAR_MASTER;
    }

    /** Whether breaking this block is allowed for her (a protection mod may cancel the break event). */
    public static boolean mayBreak(EntityLittleMaid maid, BlockPos pos, IBlockState state) {
        EntityPlayer avatar = maid.maidAvatar;
        return avatar == null || !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(maid.world, pos, state, avatar));
    }

    /** Whether right-clicking this block is allowed for her. */
    public static boolean mayUse(EntityLittleMaid maid, BlockPos pos, EnumFacing face) {
        EntityPlayer avatar = maid.maidAvatar;
        if (avatar == null) {
            return true;
        }
        return !ForgeHooks.onRightClickBlock(avatar, EnumHand.MAIN_HAND, pos, face, new Vec3d(pos).add(0.5, 0.5, 0.5)).isCanceled();
    }

    /** Right-clicks a block as her avatar, with what she holds. @return whether the block did something */
    public static boolean use(EntityLittleMaid maid, BlockPos pos, IBlockState state, EnumFacing face) {
        EntityPlayer avatar = maid.maidAvatar;
        if (avatar == null || !mayUse(maid, pos, face)) {
            return false;
        }
        Block block = state.getBlock();
        boolean did = block.onBlockActivated(maid.world, pos, state, avatar, EnumHand.MAIN_HAND, face, 0.5F, 0.5F, 0.5F);
        if (did) {
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
        }
        return did;
    }

    /** Into her main inventory; what does not fit drops at her feet. */
    public static void give(EntityLittleMaid maid, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack left = stack.copy();
        maid.maidInventory.addItemStackToInventory(left);
        if (!left.isEmpty()) {
            maid.entityDropItem(left, 0.5F);
        }
        maid.maidInventory.markDirty();
    }

    /** Takes the drops that just fell around a block (spawned this tick or last) into her inventory. */
    public static int gather(EntityLittleMaid maid, BlockPos pos) {
        return gather(maid, pos, null);
    }

    /** As {@link #gather(EntityLittleMaid, BlockPos)}, only the stacks {@code keep} accepts (null: all). */
    public static int gather(EntityLittleMaid maid, BlockPos pos, @Nullable Predicate<ItemStack> keep) {
        World world = maid.world;
        List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos).grow(1.0));
        int n = 0;
        for (EntityItem item : items) {
            if (item.isDead || item.ticksExisted > 2 || keep != null && !keep.test(item.getItem())) {
                continue;
            }
            ItemStack stack = item.getItem().copy();
            n += stack.getCount();
            item.setDead();
            give(maid, stack);
        }
        return n;
    }
}
