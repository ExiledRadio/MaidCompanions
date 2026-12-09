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
                if (maid.getAttackTarget() == null && husk.isEntityAlive()) {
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
    }
}
