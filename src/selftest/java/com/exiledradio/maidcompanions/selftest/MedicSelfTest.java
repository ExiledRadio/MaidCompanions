package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.FieldMedic;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.math.BlockPos;

/**
 * The field medic: a potion of Healing when her master is low, milk for poison (never for an omen), the best food
 * when they are hungry and never rotten flesh; a healer leaves food to her own job.
 */
final class MedicSelfTest implements SelfTest {

    @Override
    public String name() {
        return "medic";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "medic", area.add(8, 0, 8));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 10.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.DIAMOND_SWORD), 20);
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Items.ROTTEN_FLESH, 10));
            maid.maidInventory.setInventorySlotContents(1, new ItemStack(Items.BREAD, 3));
            maid.maidInventory.setInventorySlotContents(2, PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.HEALING));
            maid.maidInventory.setInventorySlotContents(3, new ItemStack(Items.MILK_BUCKET));

            master.getFoodStats().setFoodLevel(20);
            master.setHealth(5.0F);
            c.eq("potion", FieldMedic.tend(maid, master), "at 5 health she gives a potion");
            c.ok(master.getHealth() >= 9.0F, "Healing heals 4 (" + master.getHealth() + ")");
            c.eq(1, Kit.count(maid, Items.GLASS_BOTTLE), "she keeps the bottle");
            c.eq(null, FieldMedic.tend(maid, master), "nothing more to do at 9 health and full");

            master.setHealth(20.0F);
            master.addPotionEffect(new PotionEffect(MobEffects.POISON, 400));
            c.eq("milk", FieldMedic.tend(maid, master), "poisoned: milk");
            c.ok(!master.isPotionActive(MobEffects.POISON), "the poison is gone");
            c.eq(1, Kit.count(maid, Items.BUCKET), "the bucket stays with her");

            master.getFoodStats().setFoodLevel(10);
            c.eq("food", FieldMedic.tend(maid, master), "at hunger 10 she feeds them");
            c.eq(15, master.getFoodStats().getFoodLevel(), "bread, not rotten flesh (10 + 5)");
            c.eq(2, Kit.count(maid, Items.BREAD), "one bread used");
            c.eq(10, Kit.count(maid, Items.ROTTEN_FLESH), "the rotten flesh untouched");

            Kit.hand(maid, new ItemStack(Items.BREAD), 40);
            if ("Healer".equals(maid.getMaidModeString())) {
                master.getFoodStats().setFoodLevel(5);
                int before = Kit.count(maid, Items.BREAD);
                FieldMedic.tend(maid, master);
                c.eq(before, Kit.count(maid, Items.BREAD), "a healer's feeding is left to her own job");
            } else {
                c.fail("bread in her hand should make her a healer, got " + maid.getMaidModeString());
            }
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
