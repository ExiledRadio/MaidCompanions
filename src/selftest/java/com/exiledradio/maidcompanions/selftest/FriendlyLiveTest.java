package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.lmr.jobs.HarpoonerMode;
import com.exiledradio.maidcompanions.lmr.jobs.LancerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Live, 20 real seconds: friends in the line of fire. A Lancer's husk stands 8 blocks off with her master halfway
 * between; a Harpooner's husk stands 18 blocks off with a waiting maid halfway between. The husks are hurt (the lunge
 * charge strikes, a trident hits the far husk) and neither the master nor the maid is hurt or pushed.
 */
final class FriendlyLiveTest implements LiveTest {

    static final int TICKS = 400;

    private EntityPlayerMP master;
    private EntityLittleMaid lancer;
    private EntityLittleMaid harpooner;
    private EntityLittleMaid bystander;
    private EntityHusk lancerHusk;
    private EntityHusk harpoonHusk;
    private BlockPos area;
    private Vec3d bystanderAt;
    private float masterHealth;
    private float bystanderHealth;
    private int t;
    private int strikes0;
    private int hits0;
    private boolean masterHurt;
    private double masterMoved;

    @Override
    public String name() {
        return "friendly";
    }

    @Override
    public void run(Check c) throws Exception {
        area = c.area().add(4, 0, 4);
        for (int cx = (area.getX() >> 4) - 3; cx <= (area.getX() >> 4) + 4; cx++) {
            for (int cz = (area.getZ() >> 4) - 3; cz <= (area.getZ() >> 4) + 4; cz++) {
                c.world.getChunkProvider().provideChunk(cx, cz);
            }
        }
        // Lancer line along x at z+0: lancer at 0, master at 4, husk at 8.
        master = Kit.master(c, "friendly", area.add(4, 0, 0));
        // Just off her line (not so close that she bumps into him): inside the charge's reach.
        master.setPosition(area.getX() + 4.5, area.getY(), area.getZ() + 1.2);
        masterHealth = master.getHealth();
        Item spear = Registries.item("trickytrialsbackport:iron_spear");
        Item trident = Registries.item("updateaquaticbackport:trident");
        if (spear != null) {
            lancer = Kit.maid(c, master, area.getX() + 0.5, area.getY(), area.getZ() + 0.5);
            Kit.hand(lancer, new ItemStack(spear), 40);
            lancerHusk = husk(c, area.add(8, 0, 0));
            lancer.setAttackTarget(lancerHusk);
        }
        // Harpooner line along x at z+6: harpooner at 0, a waiting maid at 9, husk at 18.
        if (trident != null) {
            harpooner = Kit.maid(c, master, area.getX() + 0.5, area.getY(), area.getZ() + 6.5);
            Kit.hand(harpooner, new ItemStack(trident), 40);
            bystander = Kit.maid(c, master, area.getX() + 9.5, area.getY(), area.getZ() + 6.5);
            bystander.setMaidWait(true);
            bystanderAt = bystander.getPositionVector();
            bystanderHealth = bystander.getHealth();
            harpoonHusk = husk(c, area.add(18, 0, 6));
            harpooner.setAttackTarget(harpoonHusk);
        }
        strikes0 = LancerMode.strikes;
        hits0 = HarpoonerMode.hits;
    }

    private static EntityHusk husk(Check c, BlockPos at) {
        EntityHusk h = new EntityHusk(c.world);
        h.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        h.setNoAI(true);
        h.enablePersistence();
        c.world.spawnEntity(h);
        return h;
    }

    @Override
    public boolean tick(Check c) throws Exception {
        t++;
        masterHurt |= master.hurtTime > 0 || master.getHealth() < masterHealth;
        masterMoved = Math.max(masterMoved, Math.abs(master.motionX) + Math.abs(master.motionZ));
        // Keep each maid on her own husk (a husk that dies is replaced).
        if (lancer != null) {
            if (!lancerHusk.isEntityAlive()) {
                lancerHusk = husk(c, area.add(8, 0, 0));
            }
            if (lancer.getAttackTarget() != lancerHusk) {
                lancer.setAttackTarget(lancerHusk);
            }
        }
        if (harpooner != null) {
            if (!harpoonHusk.isEntityAlive()) {
                harpoonHusk = husk(c, area.add(18, 0, 6));
            }
            if (harpooner.getAttackTarget() != harpoonHusk) {
                harpooner.setAttackTarget(harpoonHusk);
            }
            harpooner.setPosition(area.getX() + 0.5, area.getY(), area.getZ() + 6.5);
        }
        if (t < TICKS) {
            return false;
        }
        int strikes = LancerMode.strikes - strikes0;
        int hits = HarpoonerMode.hits - hits0;
        Kit.log("friendly: lancer strikes {}, harpoon hits {}, master hurt {} moved {}, bystander {} -> {} hp, at {} -> {}", strikes, hits,
                masterHurt, masterMoved, bystanderHealth, bystander == null ? null : bystander.getHealth(), bystanderAt,
                bystander == null ? null : bystander.getPositionVector());
        if (lancer != null) {
            c.ok(strikes >= 1, "the lancer's lunge charge strikes past her master (" + strikes + ")");
        }
        if (harpooner != null) {
            c.ok(hits >= 1, "a trident flies past the maid in the way and hits the husk (" + hits + ")");
            c.ok(bystander.getHealth() >= bystanderHealth, "the maid in the way is not hurt");
            c.ok(bystander.getPositionVector().distanceTo(bystanderAt) < 0.5, "nor pushed");
        }
        c.ok(!masterHurt, "the master is not hurt");
        c.ok(masterMoved < 0.05, "nor knocked back (" + masterMoved + ")");
        for (EntityLittleMaid m : new EntityLittleMaid[] {lancer, harpooner, bystander}) {
            if (m != null) {
                m.setDead();
            }
        }
        for (EntityHusk h : new EntityHusk[] {lancerHusk, harpoonHusk}) {
            if (h != null) {
                h.setDead();
            }
        }
        Kit.remove(c, master);
        return true;
    }
}
