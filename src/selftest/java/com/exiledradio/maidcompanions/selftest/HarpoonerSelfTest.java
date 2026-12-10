package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.compat.UpdateAquatic;
import com.exiledradio.maidcompanions.lmr.jobs.HarpoonerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * The Harpooner (Update Aquatic Backport): without the mod the job is missing; with it, a trident makes her a
 * harpooner; a husk 10 blocks off is hit by a thrown trident (no melee), she keeps her own (worn by one per throw), and
 * the thrown one can't be picked up and has no Loyalty.
 */
final class HarpoonerSelfTest implements SelfTest {

    @Override
    public String name() {
        return "harpooner";
    }

    @Override
    public void run(Check c) throws Exception {
        Item trident = Registries.item(UpdateAquatic.MOD_ID + ":trident");
        if (trident == null || !UpdateAquatic.tridentsReady()) {
            c.ok(!UpdateAquatic.tridentsReady(), "Update Aquatic not installed: no Harpooner job");
            return;
        }
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "harpooner", area.add(4, 0, 16));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 6.5, area.getY(), area.getZ() + 16.5);
            ItemStack mine = new ItemStack(trident);
            Enchantment loyalty = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(UpdateAquatic.MOD_ID, "loyalty"));
            if (loyalty != null) {
                mine.addEnchantment(loyalty, 3);
            }
            Kit.hand(maid, mine, 40);
            c.eq(HarpoonerMode.MODE, maid.getMaidModeString(), "a trident makes her a harpooner");

            EntityHusk husk = new EntityHusk(c.world);
            husk.setPosition(area.getX() + 16.5, area.getY(), area.getZ() + 16.5);
            husk.setNoAI(true);
            c.world.spawnEntity(husk);
            float full = husk.getHealth();
            maid.setAttackTarget(husk);
            maid.aiAttack.setEnable(false);

            List<EntityArrow> thrown = new ArrayList<EntityArrow>();
            int t = 0;
            for (; t < 400 && husk.getHealth() >= full; t++) {
                maid.onUpdate();
                for (Entity e : c.world.loadedEntityList) {
                    if (e instanceof EntityArrow && ((EntityArrow) e).shootingEntity == maid && !thrown.contains(e)) {
                        thrown.add((EntityArrow) e);
                    }
                }
                // Thrown tridents fly: the world doesn't tick while the test runs.
                for (EntityArrow a : new ArrayList<EntityArrow>(thrown)) {
                    if (!a.isDead) {
                        a.onUpdate();
                    }
                }
                if (maid.getAttackTarget() != husk && husk.isEntityAlive()) {
                    maid.setAttackTarget(husk);
                }
            }
            ItemStack held = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
            Kit.log("harpooner: {} ticks, thrown {}, husk {}/{}, held {} damage {}, maid at {}", t, thrown.size(), husk.getHealth(), full,
                    held, held.getItemDamage(), maid.getPosition());
            c.ok(!thrown.isEmpty(), "she throws a trident");
            c.ok(husk.getHealth() < full, "the thrown trident hits the husk 10 blocks off");
            c.ok(held.getItem() == trident && held.getItemDamage() == thrown.size(), "she keeps hers, worn by one per throw");
            if (!thrown.isEmpty()) {
                EntityArrow a = thrown.get(0);
                c.ok(a.getTags().contains(HarpoonerMode.HARPOON_TAG), "the thrown copy is marked as hers");
                // Let it fall and land, then the server tick removes it.
                HarpoonerMode.Harpoons harpoons = new HarpoonerMode.Harpoons();
                for (int i = 0; i < 300 && !a.isDead; i++) {
                    a.onUpdate();
                    maid.onUpdate();
                    harpoons.onTick(new net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent(
                            net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END));
                }
                c.ok(a.isDead, "the thrown copy is gone once it lands");
                c.eq(0, Kit.count(maid, trident), "she never picks up a second trident (hers is in her hand slot)");
                if (loyalty != null) {
                    ItemStack copy = (ItemStack) a.getClass().getMethod("thrownStack").invoke(a);
                    c.ok(!EnchantmentHelper.getEnchantments(copy).containsKey(loyalty), "the thrown copy has no Loyalty");
                }
            }
            for (EntityArrow a : thrown) {
                a.setDead();
            }
            husk.setDead();
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
        // Her aim leads and allows for the drop: the flight it picks passes through the target.
        aimCheck(c, 24, 0, 0.15, "a husk 24 blocks off walking across");
        aimCheck(c, 32, -4, 0.0, "a husk 32 blocks off and 4 down");
        aimCheck(c, 12, 3, 0.1, "a husk 12 blocks off and 3 up, walking across");
    }

    /** Throws (on paper) from the origin at a husk {@code far} blocks along x, walking {@code speed} a tick along z. */
    private static void aimCheck(Check c, double far, double up, double speed, String what) {
        net.minecraft.entity.monster.EntityHusk h = new net.minecraft.entity.monster.EntityHusk(c.world);
        h.setPosition(far, up, 0);
        h.lastTickPosX = far;
        h.lastTickPosZ = -speed;
        double y0 = 1.4;
        double[] dir = HarpoonerMode.aim(0, y0, 0, h);
        double n = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        double vx = dir[0] / n * HarpoonerMode.SPEED;
        double vy = dir[1] / n * HarpoonerMode.SPEED;
        double vz = dir[2] / n * HarpoonerMode.SPEED;
        double x = 0;
        double y = y0;
        double z = 0;
        double best = Double.MAX_VALUE;
        for (int t = 1; t <= 100; t++) {
            // Sub-steps: the trident's tick checks the whole segment it moves.
            for (int k = 1; k <= 10; k++) {
                double px = x + vx * k / 10.0;
                double py = y + vy * k / 10.0;
                double pz = z + vz * k / 10.0;
                double hz = speed * t;
                double dx = px - far;
                double dy = py - (up + h.height * 0.5);
                double dz = pz - hz;
                best = Math.min(best, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
            x += vx;
            y += vy;
            z += vz;
            vx *= 0.99;
            vy = vy * 0.99 - 0.05;
            vz *= 0.99;
        }
        Kit.log("harpooner aim: {}: closest {}", what, best);
        c.ok(best < 0.6, "her aim meets " + what + " (closest " + String.format("%.2f", best) + ")");
    }
}
