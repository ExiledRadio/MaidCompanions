package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Hooks;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * The quartermaster: low hotbar stacks are topped up from a following maid's matching stacks; stacks above the
 * threshold, items off the list and her sugar are not; an archer keeps her arrows; a waiting maid gives nothing.
 */
final class QuartermasterSelfTest implements SelfTest {

    @Override
    public String name() {
        return "quartermaster";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "quartermaster", area.add(8, 0, 8));
        boolean message = ModConfig.quartermaster.message;
        ModConfig.quartermaster.message = false;
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 10.5, 100, area.getZ() + 8.5);
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Blocks.TORCH, 64));
            maid.maidInventory.setInventorySlotContents(1, new ItemStack(Items.ARROW, 20));
            maid.maidInventory.setInventorySlotContents(2, new ItemStack(Items.SUGAR, 10));
            maid.maidInventory.setInventorySlotContents(3, new ItemStack(Items.BREAD, 10));
            maid.maidInventory.setInventorySlotContents(4, new ItemStack(Items.DIAMOND, 10));
            master.inventory.setInventorySlotContents(0, new ItemStack(Blocks.TORCH, 3));
            master.inventory.setInventorySlotContents(1, new ItemStack(Items.ARROW, 10));
            master.inventory.setInventorySlotContents(2, new ItemStack(Items.SUGAR, 1));
            master.inventory.setInventorySlotContents(3, new ItemStack(Items.DIAMOND, 1));
            master.inventory.setInventorySlotContents(40, new ItemStack(Items.BREAD, 2));

            Hooks.quartermaster.restock(master);
            c.eq(64, master.inventory.getStackInSlot(0).getCount(), "3 torches topped up to 64");
            c.eq(3, Kit.count(maid, net.minecraft.item.Item.getItemFromBlock(Blocks.TORCH)), "her 64 less 61");
            c.eq(10, master.inventory.getStackInSlot(1).getCount(), "10 arrows is above the threshold (8): left alone");
            c.eq(1, master.inventory.getStackInSlot(2).getCount(), "sugar is not on the list");
            c.eq(1, master.inventory.getStackInSlot(3).getCount(), "nor are diamonds");
            c.eq(12, master.inventory.getStackInSlot(40).getCount(), "the offhand's 2 bread get her 10");

            master.inventory.getStackInSlot(1).setCount(5);
            Kit.hand(maid, new ItemStack(Items.BOW), 40);
            c.eq("Archer", maid.getMaidModeString(), "a bow makes her an archer");
            Hooks.quartermaster.restock(master);
            c.eq(5, master.inventory.getStackInSlot(1).getCount(), "an archer keeps her arrows");

            Kit.hand(maid, new ItemStack(Items.DIAMOND_SWORD), 40);
            Hooks.quartermaster.restock(master);
            c.eq(25, master.inventory.getStackInSlot(1).getCount(), "a fencer hands over all 20");

            master.inventory.getStackInSlot(0).setCount(1);
            maid.setMaidWait(true);
            Hooks.quartermaster.restock(master);
            c.eq(1, master.inventory.getStackInSlot(0).getCount(), "a waiting maid gives nothing");
            maid.setMaidWait(false);
            maid.setPosition(master.posX + 20, 100, master.posZ);
            Hooks.quartermaster.restock(master);
            c.eq(1, master.inventory.getStackInSlot(0).getCount(), "nor one out of range");

            // Her first slots pick what she tops up: cobblestone there, torches further down.
            maid.setPosition(master.posX + 2, 100, master.posZ);
            for (int i = 0; i < 18; i++) {
                maid.maidInventory.setInventorySlotContents(i, ItemStack.EMPTY);
            }
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Items.SUGAR, 10));
            maid.maidInventory.setInventorySlotContents(1, new ItemStack(Blocks.COBBLESTONE, 64));
            maid.maidInventory.setInventorySlotContents(6, new ItemStack(Blocks.TORCH, 64));
            master.inventory.setInventorySlotContents(4, new ItemStack(Blocks.COBBLESTONE, 2));
            master.inventory.setInventorySlotContents(5, new ItemStack(Blocks.DIRT, 1));
            Hooks.quartermaster.restock(master);
            c.eq(64, master.inventory.getStackInSlot(4).getCount(), "cobblestone in her first slots: she tops it up");
            c.eq(1, master.inventory.getStackInSlot(0).getCount(), "torches further down: not while she has picks");
            maid.maidInventory.setInventorySlotContents(1, ItemStack.EMPTY);
            Hooks.quartermaster.restock(master);
            c.eq(64, master.inventory.getStackInSlot(0).getCount(), "her first slots empty (sugar aside): the list again, torches");
            c.eq(1, master.inventory.getStackInSlot(5).getCount(), "she has no dirt: none given");
            maid.setDead();
        } finally {
            ModConfig.quartermaster.message = message;
            Kit.remove(c, master);
        }
    }
}
