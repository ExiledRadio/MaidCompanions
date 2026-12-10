package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.compat.TrickyTrials;
import com.exiledradio.maidcompanions.lmr.jobs.LancerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * The Lancer (Tricky Trials Backport): without the mod the job is missing; with it, a spear makes her a lancer, and
 * against a husk 8 blocks off she raises the spear and makes her lunge charge, and the charge itself hurts the husk.
 */
final class LancerSelfTest implements SelfTest {

    @Override
    public String name() {
        return "lancer";
    }

    @Override
    public void run(Check c) throws Exception {
        Item spear = Registries.item(TrickyTrials.MOD_ID + ":iron_spear");
        if (spear == null || !TrickyTrials.spearsReady()) {
            c.ok(!TrickyTrials.spearsReady(), "Tricky Trials not installed: no Lancer job");
            return;
        }
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "lancer", area.add(4, 0, 16));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 6.5, area.getY(), area.getZ() + 16.5);
            Kit.hand(maid, new ItemStack(spear), 40);
            c.eq(LancerMode.MODE, maid.getMaidModeString(), "a spear makes her a lancer");

            // A husk: it doesn't burn in the sun, and it stands still (no AI) so the test is hers alone.
            EntityHusk husk = new EntityHusk(c.world);
            husk.setPosition(area.getX() + 14.5, area.getY(), area.getZ() + 16.5);
            husk.setNoAI(true);
            c.world.spawnEntity(husk);
            float full = husk.getHealth();
            maid.setAttackTarget(husk);
            // Her melee off: what hurts the husk is the charge alone.
            maid.aiAttack.setEnable(false);

            int strikes0 = LancerMode.strikes;
            boolean raised = false;
            boolean hitWhileCharging = false;
            int t = 0;
            for (; t < 1200 && husk.isEntityAlive() && !hitWhileCharging; t++) {
                float before = husk.getHealth();
                // Time passes, as it would between ticks: the spear spaces its hits on one target by world time.
                c.world.getWorldInfo().setWorldTotalTime(c.world.getTotalWorldTime() + 1);
                maid.onUpdate();
                boolean charging = maid.isHandActive() && maid.getActiveItemStack().getItem() == spear;
                raised |= charging;
                if (husk.getHealth() < before) {
                    Kit.log("lancer: hit at {} for {}, charging {}, distance {}", t, before - husk.getHealth(), charging, maid.getDistance(husk));
                }
                if (husk.getHealth() < before && (charging || raised)) {
                    hitWhileCharging = true;
                }
                // The husk doesn't tick; let it be hurt again.
                husk.hurtResistantTime = 0;
                if (maid.getAttackTarget() != husk && husk.isEntityAlive()) {
                    maid.setAttackTarget(husk);
                }
            }
            Kit.log("lancer: {} ticks, raised {}, hit while charging {}, husk {}/{} alive {}, maid at {}", t, raised, hitWhileCharging,
                    husk.getHealth(), full, husk.isEntityAlive(), maid.getPosition());
            c.ok(raised, "she raises the spear to charge");
            c.ok(hitWhileCharging || !husk.isEntityAlive() || husk.getHealth() < full, "the husk is hurt");
            c.ok(hitWhileCharging, "the charge itself hits");
            c.ok(LancerMode.strikes > strikes0, "the lunge charge strikes its target");
            husk.setDead();
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
