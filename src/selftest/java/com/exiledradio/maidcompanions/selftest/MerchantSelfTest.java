package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.MerchantMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

/**
 * The Merchant: emeralds make her a merchant; a villager 5 blocks off buys 20 wheat for an emerald and sugar for an
 * emerald; she walks over and sells 40 of her 45 wheat in two trades (the villager counts both), keeps her sugar, and
 * has 2 more emeralds.
 */
final class MerchantSelfTest implements SelfTest {

    /** Her emeralds, the ones in her hand included (what she earns may join them). */
    private static int emeralds(EntityLittleMaid maid) {
        ItemStack hand = maid.maidInventory.getStackInSlot(net.blacklab.lmr.inventory.InventoryLittleMaid.handInventoryOffset);
        return Kit.count(maid, Items.EMERALD) + (hand.getItem() == Items.EMERALD ? hand.getCount() : 0);
    }

    @Override
    public String name() {
        return "merchant";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "merchant", area.add(8, 0, 6));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, area.getY(), area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.EMERALD), 40);
            c.eq(MerchantMode.MODE, maid.getMaidModeString(), "emeralds make her a merchant");
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Items.WHEAT, 45));
            maid.maidInventory.setInventorySlotContents(1, new ItemStack(Items.SUGAR, 10));
            maid.maidInventory.markDirty();
            int sugar = Kit.count(maid, Items.SUGAR);

            EntityVillager villager = new EntityVillager(c.world, 0);
            villager.setPosition(area.getX() + 13.5, area.getY(), area.getZ() + 10.5);
            villager.setNoAI(true);
            c.world.spawnEntity(villager);
            // Its own offer list, set directly: getRecipes may hand out a copy.
            MerchantRecipeList offers = new MerchantRecipeList();
            MerchantRecipe wheat = new MerchantRecipe(new ItemStack(Items.WHEAT, 20), new ItemStack(Items.EMERALD));
            offers.add(new MerchantRecipe(new ItemStack(Items.SUGAR, 1), new ItemStack(Items.EMERALD)));
            offers.add(wheat);
            net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager, offers, "field_70963_i");
            int emeralds = emeralds(maid);
            int xp0 = com.exiledradio.maidcompanions.lmr.jobs.MerchantMode.tradeXp;

            int t = 0;
            for (; t < 1500 && Kit.count(maid, Items.WHEAT) > 5; t++) {
                maid.onUpdate();
            }
            Kit.log("merchant: {} ticks, wheat {}, emeralds {}, sugar {}, uses {}, maid at {}", t, Kit.count(maid, Items.WHEAT),
                    emeralds(maid) - emeralds, Kit.count(maid, Items.SUGAR), wheat.getToolUses(), maid.getPosition());
            // A few ticks more: orbs can follow a trade by a tick.
            for (int i = 0; i < 3; i++) {
                maid.onUpdate();
            }
            c.eq(5, Kit.count(maid, Items.WHEAT), "she sells 40 of her 45 wheat");
            c.eq(2, emeralds(maid) - emeralds, "for 2 emeralds");
            c.eq(2, wheat.getToolUses(), "the villager counts both trades");
            c.eq(sugar, Kit.count(maid, Items.SUGAR), "she never sells her sugar");
            c.ok(com.exiledradio.maidcompanions.lmr.jobs.MerchantMode.tradeXp > xp0, "the trades' experience orbs are hers");
            c.eq(0, c.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityXPOrb.class, villager.getEntityBoundingBox().grow(3),
                    o -> !o.isDead).size(),
                    "no orbs left lying by the villager");
            villager.setDead();
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
