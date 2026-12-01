package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.StorageDepositAI;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.math.BlockPos;

/**
 * The porter: a full maid working on her own puts what she carries in a shulker box (any container, not a chest); she
 * keeps her sugar; with a vanilla chest near she leaves it to LittleMaidReengaged; and left to her own AI she walks
 * to the box and fills it.
 */
final class PorterSelfTest implements SelfTest {

    @Override
    public String name() {
        return "porter";
    }

    private static void fill(EntityLittleMaid maid) {
        for (int i = 0; i < 18; i++) {
            maid.maidInventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        maid.maidInventory.setInventorySlotContents(5, new ItemStack(Items.SUGAR, 3));
        maid.maidInventory.markDirty();
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        // Her master beside the box: a maid more than 12 blocks from them teleports to them while following.
        EntityPlayerMP master = Kit.master(c, "porter", area.add(20, 0, 20));
        try {
            BlockPos box = area.add(16, 0, 16);
            c.world.setBlockState(box, Blocks.PURPLE_SHULKER_BOX.getDefaultState());
            EntityLittleMaid maid = Kit.maid(c, master, box.getX() + 4.5, 100, box.getZ() + 0.5);
            maid.setFreedom(true);
            fill(maid);
            c.ok(maid.isFreedom() && maid.maidInventory.getFirstEmptyStack() == -1, "a full maid on her own");

            StorageDepositAI ai = new StorageDepositAI(maid);
            Kit.log("porter wants {} (freedom {} contractEX {} waitEx {} empty {}) find {} tile {}", StorageDepositAI.wants(maid), maid.isFreedom(),
                    maid.isContractEX(), maid.isMaidWaitEx(), maid.maidInventory.getFirstEmptyStack(), ai.find(maid), c.world.getTileEntity(box));
            c.ok(ai.shouldExecute(), "she goes for the shulker box");

            int moved = StorageDepositAI.deposit(maid, box);
            TileEntityShulkerBox tile = (TileEntityShulkerBox) c.world.getTileEntity(box);
            c.eq(17 * 64, moved, "17 stacks of dirt go in");
            c.eq(3, Kit.count(maid, Items.SUGAR), "she keeps her sugar");
            int inBox = 0;
            for (int i = 0; i < tile.getSizeInventory(); i++) {
                inBox += tile.getStackInSlot(i).getItem() == Item(Blocks.DIRT) ? tile.getStackInSlot(i).getCount() : 0;
            }
            c.eq(17 * 64, inBox, "and the box holds them");

            tile.clear();
            fill(maid);
            BlockPos chest = box.add(7, 0, 2);
            c.world.setBlockState(chest, Blocks.CHEST.getDefaultState());
            StorageDepositAI withChest = new StorageDepositAI(maid);
            c.ok(!withChest.shouldExecute(), "with a vanilla chest near, she leaves it to LittleMaidReengaged's porter");
            c.world.setBlockToAir(chest);

            // Her own AI, from 4 blocks away.
            maid.setPosition(box.getX() + 4.5, 100, box.getZ() + 0.5);
            int t = 0;
            for (; t < 600 && maid.maidInventory.getFirstEmptyStack() == -1; t++) {
                maid.onUpdate();
            }
            Kit.log("porter live: {} ticks, maid at {}, mode {}", t, maid.getPosition(), maid.getMaidModeString());
            c.ok(maid.maidInventory.getFirstEmptyStack() != -1, "left to herself she empties into the box (" + t + " ticks)");
            maid.setDead();
            c.world.setBlockToAir(box);
        } finally {
            Kit.remove(c, master);
        }
    }

    private static net.minecraft.item.Item Item(net.minecraft.block.Block b) {
        return net.minecraft.item.Item.getItemFromBlock(b);
    }
}
