package com.exiledradio.maidcompanions.lmr.combat;

import com.exiledradio.maidcompanions.ModConfig;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.material.Material;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * The Patrol stance: a banner in her offhand while she has a fighting job, in freedom mode. She walks a loop of 8
 * points around her home ({@code patrol.radius}, inside her home distance), pausing at each to look around; her own
 * fighting goals take over when a hostile comes near, and she goes back to the loop after. A point she can't reach is
 * skipped this round. Hops between points are short, so pathfinding stays cheap.
 */
public final class PatrolStance {

    static final int POINTS = 8;
    static final int PAUSE = 40;
    /** Updates without getting closer before she skips a point. */
    static final int STALL = 100;
    /** A point is a waypoint: this close counts. */
    static final double ARRIVED_SQ = 3.0 * 3.0;

    private PatrolStance() {
    }

    public static boolean banner(EntityLittleMaid maid) {
        return maid.maidInventory.getStackInSlot(GuardStance.OFFHAND_SLOT).getItem() instanceof ItemBanner;
    }

    /** Whether she patrols: the stance on, a banner in her offhand, in freedom mode with a home, a fighting job. */
    public static boolean patrolling(EntityLittleMaid maid) {
        return ModConfig.patrol.enabled && maid.isEntityAlive() && maid.isContractEX() && !maid.isMaidWait() && maid.isFreedom()
                && maid.hasHome() && (maid.aiAttack.getEnable() || maid.aiShooting.getEnable()) && banner(maid);
    }

    /** The loop's radius: the config's, kept 2 blocks inside her home distance. */
    public static int radius(EntityLittleMaid maid) {
        int r = ModConfig.patrol.radius;
        float home = maid.getMaximumHomeDistance();
        if (home > 0 && home - 2 < r) {
            r = Math.max(2, (int) home - 2);
        }
        return r;
    }

    /** Point {@code i} of the loop around {@code home}, on standable ground near home's height, or null. */
    @Nullable
    public static BlockPos point(World world, BlockPos home, int r, int i) {
        double a = 2 * Math.PI * i / POINTS;
        int x = home.getX() + MathHelper.floor(r * Math.cos(a) + 0.5);
        int z = home.getZ() + MathHelper.floor(r * Math.sin(a) + 0.5);
        for (int y = home.getY() + 4; y >= home.getY() - 6; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (!world.isBlockLoaded(p)) {
                return null;
            }
            Material below = world.getBlockState(p.down()).getMaterial();
            if (below.isSolid() && !world.getBlockState(p).getMaterial().blocksMovement()
                    && !world.getBlockState(p.up()).getMaterial().blocksMovement() && !world.getBlockState(p).getMaterial().isLiquid()) {
                return p;
            }
        }
        return null;
    }

    /** Added to every maid: walks the loop while she patrols. Movement only, so her fighting goals come first. */
    public static final class Walk extends EntityAIBase {
        private final EntityLittleMaid maid;
        private int next = -1;
        @Nullable
        private BlockPos target;
        private int travel;
        private int pause;
        private int visits;
        private int stalled;
        private double closest;

        public Walk(EntityLittleMaid maid) {
            this.maid = maid;
            setMutexBits(1);
        }

        @Override
        public boolean shouldExecute() {
            return !maid.world.isRemote && maid.getAttackTarget() == null && patrolling(maid);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return shouldExecute();
        }

        @Override
        public void resetTask() {
            target = null;
            maid.getNavigator().clearPath();
        }

        /** How many points she has reached. For tests and debugging. */
        public int visits() {
            return visits;
        }

        /** The point she heads for now. For tests and debugging. */
        @Nullable
        public BlockPos target() {
            return target;
        }

        @Override
        public void updateTask() {
            if (pause > 0) {
                pause--;
                if (pause % 20 == 0) {
                    maid.rotationYawHead += 90.0F;
                }
                return;
            }
            if (target == null) {
                BlockPos home = maid.getHomePosition();
                int r = radius(maid);
                if (next < 0) {
                    // Start at the point nearest her.
                    double best = Double.MAX_VALUE;
                    for (int i = 0; i < POINTS; i++) {
                        BlockPos p = point(maid.world, home, r, i);
                        if (p != null && p.distanceSq(maid.getPosition()) < best) {
                            best = p.distanceSq(maid.getPosition());
                            next = i;
                        }
                    }
                    if (next < 0) {
                        return;
                    }
                }
                for (int tries = 0; tries < POINTS && target == null; tries++) {
                    target = point(maid.world, home, r, next);
                    next = (next + 1) % POINTS;
                }
                travel = 0;
                stalled = 0;
                closest = Double.MAX_VALUE;
                if (target == null) {
                    return;
                }
            }
            if (maid.getDistanceSqToCenter(target) <= ARRIVED_SQ) {
                maid.getNavigator().clearPath();
                target = null;
                pause = PAUSE;
                visits++;
                return;
            }
            // Given up only when she stops getting closer, not when she is slow.
            double d = maid.getDistanceSqToCenter(target);
            if (d < closest - 0.25) {
                closest = d;
                stalled = 0;
            }
            if (travel++ % 20 == 0 && !maid.getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.8)
                    || ++stalled > STALL) {
                target = null;
            }
        }
    }
}
