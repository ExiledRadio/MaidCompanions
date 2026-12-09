package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.combat.GuardStance;
import com.exiledradio.maidcompanions.lmr.combat.PatrolStance;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

import java.util.HashSet;
import java.util.Set;

/**
 * The Patrol stance: a Fencer in freedom mode with a banner in her offhand walks the loop around her home, reaching
 * several of its points and staying inside it; without the banner she doesn't patrol.
 */
final class PatrolSelfTest implements SelfTest {

    @Override
    public String name() {
        return "patrol";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "patrol", area.add(16, 0, 14));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 16.5, area.getY(), area.getZ() + 16.5);
            Kit.hand(maid, new ItemStack(Items.IRON_SWORD), 40);
            // Home in the middle of the test floor (following may have moved her while she took the sword).
            maid.setFreedom(true);
            maid.setPositionAndUpdate(area.getX() + 16.5, area.getY(), area.getZ() + 16.5);
            maid.getNavigator().clearPath();
            maid.setHomePosAndDistance(area.add(16, 0, 16), 16);
            c.ok(!PatrolStance.patrolling(maid), "no banner: no patrol");
            maid.maidInventory.setInventorySlotContents(GuardStance.OFFHAND_SLOT, new ItemStack(Items.BANNER));
            maid.maidInventory.markDirty();
            c.ok(PatrolStance.patrolling(maid), "a banner in a free Fencer's offhand: she patrols (home " + maid.getHomePosition() + ", "
                    + maid.getMaximumHomeDistance() + ")");

            BlockPos home = maid.getHomePosition();
            int r = PatrolStance.radius(maid);
            BlockPos[] points = new BlockPos[8];
            for (int i = 0; i < 8; i++) {
                points[i] = PatrolStance.point(c.world, home, r, i);
            }
            PatrolStance.Walk walk = null;
            for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry e : maid.tasks.taskEntries) {
                if (e.action instanceof PatrolStance.Walk) {
                    walk = (PatrolStance.Walk) e.action;
                }
            }
            c.ok(walk != null, "every maid has the patrol walk");
            Set<Integer> reached = new HashSet<Integer>();
            double farthest = 0;
            Object stray = null;
            for (int t = 0; t < 3000 && (walk == null || walk.visits() < 5); t++) {
                // The walk is under test, not her fighting: a mob another suite left must not hold her up.
                if (maid.getAttackTarget() != null) {
                    stray = maid.getAttackTarget();
                    maid.setAttackTarget(null);
                }
                maid.onUpdate();
                for (int i = 0; i < 8; i++) {
                    if (points[i] != null && maid.getDistanceSqToCenter(points[i]) <= 3.0 * 3.0) {
                        reached.add(i);
                    }
                }
                farthest = Math.max(farthest, Math.sqrt(maid.getDistanceSq(home)));
            }
            Kit.log("patrol: radius {}, visits {}, near points {}, farthest {}, maid at {}, stray target {}", r, walk == null ? -1 : walk.visits(),
                    reached, farthest, maid.getPosition(), stray);
            c.ok(walk != null && walk.visits() >= 5, "she walks the loop: 5 points reached");
            c.ok(reached.size() >= 3, "different points of it, not one");
            c.ok(farthest <= r + 3, "she stays on it (farthest " + farthest + " of " + r + ")");
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
