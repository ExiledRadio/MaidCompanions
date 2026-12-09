package com.exiledradio.maidcompanions.lmr.jobs;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The shape every block job shares: look around for a block worth working on, walk to it, work on it (one tick or
 * many), then look again. Runs on no mutex: LittleMaidReengaged's own block search holds the movement lock the whole
 * time a working maid has a job, so this steers her path itself, and leaves it alone while another goal is taking her
 * somewhere else.
 *
 * <p>Only blocks in her work area count ({@link Work#allowed}). A block she could not reach or work is skipped for a
 * minute.
 */
public abstract class BlockWorkAI extends EntityAIBase {

    static final int GIVE_UP_TICKS = 300;
    static final long SKIP_TICKS = 1200;

    protected final EntityLittleMaid maid;
    @Nullable
    protected BlockPos target;
    private int cooldown;
    protected int ticks;
    private final Map<BlockPos, Long> skipped = new HashMap<BlockPos, Long>();

    protected BlockWorkAI(EntityLittleMaid maid) {
        this.maid = maid;
        setMutexBits(0);
    }

    /** Whether she does this work now: her job, her switches. Checked often, so cheap. */
    protected abstract boolean active();

    /** Whether this block is one to work on. */
    protected abstract boolean wanted(World world, BlockPos pos, IBlockState state);

    /**
     * She is in reach of the target: work on it.
     *
     * @return true when done with it (worked or not), false to keep going next tick
     */
    protected abstract boolean work(BlockPos pos);

    /** How far she looks, across. */
    protected int radius() {
        return 8;
    }

    protected int down() {
        return 2;
    }

    protected int up() {
        return 3;
    }

    /** Squared distance from her eyes to the block's center within which she works on it. */
    protected double reachSq() {
        return 3.5 * 3.5;
    }

    /** Ticks between looks around. */
    protected int searchEvery() {
        return 40;
    }

    @Override
    public boolean shouldExecute() {
        if (--cooldown > 0) {
            return false;
        }
        cooldown = searchEvery();
        if (maid.world.isRemote || maid.isMaidWaitEx() || !maid.isContractEX() || !active()) {
            return false;
        }
        target = find();
        return target != null;
    }

    @Override
    public void startExecuting() {
        ticks = 0;
        moveTo();
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (target == null || ticks >= GIVE_UP_TICKS || maid.isMaidWaitEx() || !active()) {
            return false;
        }
        return wanted(maid.world, target, maid.world.getBlockState(target)) && Work.allowed(maid, target);
    }

    @Override
    public void updateTask() {
        ticks++;
        if (target == null) {
            return;
        }
        maid.getLookHelper().setLookPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 30.0F, 30.0F);
        if (!inReach(target)) {
            if (ticks % 10 == 1 && !headingThere()) {
                moveTo();
            }
            return;
        }
        maid.getNavigator().clearPath();
        if (work(target)) {
            target = null;
        }
    }

    @Override
    public void resetTask() {
        if (target != null) {
            skipped.put(target, maid.world.getTotalWorldTime());
        }
        target = null;
    }

    protected boolean inReach(BlockPos pos) {
        double dx = pos.getX() + 0.5 - maid.posX;
        double dy = pos.getY() + 0.5 - (maid.posY + maid.getEyeHeight());
        double dz = pos.getZ() + 0.5 - maid.posZ;
        return dx * dx + dy * dy + dz * dz <= reachSq();
    }

    protected void moveTo() {
        if (target != null) {
            maid.getNavigator().tryMoveToXYZ(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        }
    }

    /** Whether her current path ends near the target. */
    private boolean headingThere() {
        Path path = maid.getNavigator().getPath();
        if (path == null || path.isFinished() || path.getFinalPathPoint() == null) {
            return false;
        }
        PathPoint end = path.getFinalPathPoint();
        return target != null && target.distanceSq(end.x, end.y, end.z) <= 9.0;
    }

    /**
     * Positions worth a look, for jobs on tile entities (hives, chests): far fewer than every block in range. Null
     * looks at every block in the box around her.
     */
    @Nullable
    protected Iterable<BlockPos> candidates() {
        return null;
    }

    /** Tile entities within {@code radius()} across and {@code down()}/{@code up()} of her, in loaded chunks. */
    protected java.util.List<BlockPos> tilesAround() {
        java.util.List<BlockPos> out = new java.util.ArrayList<BlockPos>();
        BlockPos at = maid.getPosition();
        int r = radius();
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                if (!maid.world.isBlockLoaded(new BlockPos(cx << 4, 64, cz << 4))) {
                    continue;
                }
                for (BlockPos p : maid.world.getChunk(cx, cz).getTileEntityMap().keySet()) {
                    int dy = p.getY() - at.getY();
                    if (Math.abs(p.getX() - at.getX()) <= r && Math.abs(p.getZ() - at.getZ()) <= r && dy >= -down() && dy <= up()) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    /** The nearest wanted block in her work area, or null. */
    @Nullable
    public BlockPos find() {
        World world = maid.world;
        long now = world.getTotalWorldTime();
        for (Iterator<Map.Entry<BlockPos, Long>> it = skipped.entrySet().iterator(); it.hasNext(); ) {
            if (now - it.next().getValue() > SKIP_TICKS) {
                it.remove();
            }
        }
        BlockPos at = maid.getPosition();
        int r = radius();
        double best = Double.MAX_VALUE;
        BlockPos found = null;
        Iterable<BlockPos> some = candidates();
        if (some != null) {
            for (BlockPos c : some) {
                double d = c.distanceSq(at);
                if (d < best && !skipped.containsKey(c) && wanted(world, c, world.getBlockState(c)) && Work.allowed(maid, c)) {
                    best = d;
                    found = c.toImmutable();
                }
            }
            return found;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -down(); dy <= up(); dy++) {
                    p.setPos(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
                    double d = dx * dx + dy * dy + dz * dz;
                    if (d >= best || !world.isBlockLoaded(p)) {
                        continue;
                    }
                    IBlockState state = world.getBlockState(p);
                    if (wanted(world, p, state) && !skipped.containsKey(p) && Work.allowed(maid, p)) {
                        best = d;
                        found = p.toImmutable();
                    }
                }
            }
        }
        return found;
    }
}
