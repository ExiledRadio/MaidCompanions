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

import java.util.ArrayList;
import java.util.List;

/**
 * Live: a Lancer and a Harpooner follow their master on a stone floor while husks come at them, over 30 real seconds.
 * The Harpooner throws tridents; the Lancer charges, but not over and over (each charge plays the spear's sound).
 */
final class ArenaLiveTest implements LiveTest {

    static final int TICKS = 600;

    private EntityPlayerMP master;
    private EntityLittleMaid lancer;
    private EntityLittleMaid harpooner;
    private final List<EntityHusk> husks = new ArrayList<EntityHusk>();
    private BlockPos area;
    private int t;
    private int charges0;
    private int thrown0;

    @Override
    public String name() {
        return "arena";
    }

    @Override
    public void run(Check c) throws Exception {
        area = c.area();
        master = Kit.master(c, "arena", area.add(16, 0, 6));
        // A ring of loaded chunks around: the world updates an entity only with 32 loaded blocks all around it.
        for (int cx = (area.getX() >> 4) - 3; cx <= (area.getX() >> 4) + 5; cx++) {
            for (int cz = (area.getZ() >> 4) - 3; cz <= (area.getZ() >> 4) + 5; cz++) {
                c.world.getChunkProvider().provideChunk(cx, cz);
            }
        }
        Item spear = Registries.item("trickytrialsbackport:iron_spear");
        Item trident = Registries.item("updateaquaticbackport:trident");
        if (spear != null) {
            lancer = Kit.maid(c, master, area.getX() + 14.5, area.getY(), area.getZ() + 6.5);
            Kit.hand(lancer, new ItemStack(spear), 40);
            c.eq(LancerMode.MODE, lancer.getMaidModeString(), "a lancer");
        }
        if (trident != null) {
            harpooner = Kit.maid(c, master, area.getX() + 18.5, area.getY(), area.getZ() + 6.5);
            Kit.hand(harpooner, new ItemStack(trident), 40);
            c.eq(HarpoonerMode.MODE, harpooner.getMaidModeString(), "a harpooner");
        }
        wave(c);
        charges0 = LancerMode.charges;
        thrown0 = HarpoonerMode.thrown;
    }

    private void wave(Check c) {
        for (int i = 0; i < 3; i++) {
            EntityHusk h = new EntityHusk(c.world);
            h.setPosition(area.getX() + 10.5 + 6 * i, area.getY(), area.getZ() + 26.5);
            c.world.spawnEntity(h);
            husks.add(h);
        }
    }

    @Override
    public boolean tick(Check c) throws Exception {
        t++;
        master.setPosition(area.getX() + 16.5, area.getY(), area.getZ() + 6.5);
        // Husks go for players who can be hurt: keep the master alive instead.
        master.setHealth(master.getMaxHealth());
        boolean any = false;
        for (EntityHusk h : husks) {
            any |= h.isEntityAlive();
        }
        if (!any && t < TICKS - 200) {
            husks.clear();
            wave(c);
        }
        if (t % 100 == 0) {
            EntityHusk h0 = husks.isEmpty() ? null : husks.get(0);
            Kit.log("arena {}: husk {} alive {} target {}", t, h0 == null ? null : h0.getPosition(), h0 != null && h0.isEntityAlive(),
                    h0 == null ? null : h0.getAttackTarget());
            Kit.log("arena {}: charges {}, thrown {}, lancer {} target {}, harpooner {} target {} dist {}", t,
                    LancerMode.charges - charges0, HarpoonerMode.thrown - thrown0,
                    lancer == null ? null : lancer.getPosition(), lancer == null ? null : lancer.getAttackTarget(),
                    harpooner == null ? null : harpooner.getPosition(), harpooner == null ? null : harpooner.getAttackTarget(),
                    harpooner == null || harpooner.getAttackTarget() == null ? -1 : harpooner.getDistance(harpooner.getAttackTarget()));
        }
        if (t < TICKS) {
            return false;
        }
        int charges = LancerMode.charges - charges0;
        int thrown = HarpoonerMode.thrown - thrown0;
        Kit.log("arena: {} ticks, lancer charges {}, harpooner throws {}", t, charges, thrown);
        if (harpooner != null) {
            c.ok(thrown >= 2, "the harpooner throws tridents (" + thrown + ")");
        }
        if (lancer != null) {
            c.ok(charges >= 1, "the lancer charges (" + charges + ")");
            c.ok(charges <= 15, "the lancer doesn't restart her charge over and over (" + charges + " in 30 s)");
        }
        for (EntityHusk h : husks) {
            h.setDead();
        }
        if (lancer != null) {
            lancer.setDead();
        }
        if (harpooner != null) {
            harpooner.setDead();
        }
        Kit.remove(c, master);
        return true;
    }
}
