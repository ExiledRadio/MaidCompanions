package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.SorterMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;

/**
 * Live: the demo's Sorter station as the demo builds it, over 90 real seconds. A trapped chest input (cobblestone,
 * dirt, wheat, bones, iron, cobblestone) 2 west and 2 south of her; a chest holding cobblestone 2 east, one holding
 * dirt 2 east and 5 south, an empty one 2 west and 5 south. She works on her own (freedom), her master nearby.
 * Cobblestone ends in the cobblestone chest, dirt in the dirt chest, and nothing goes back into the input.
 */
final class SorterLiveTest implements LiveTest {

    static final int TICKS = 1800;

    private EntityPlayerMP master;
    private EntityLittleMaid maid;
    private BlockPos area;
    private TileEntityChest input;
    private TileEntityChest cobbleChest;
    private TileEntityChest dirtChest;
    private TileEntityChest emptyChest;
    private int t;
    private int inputPeak;

    @Override
    public String name() {
        return "sorterlive";
    }

    @Override
    public void run(Check c) throws Exception {
        area = c.area().add(8, 0, 8);
        master = Kit.master(c, "sorterlive", area.add(0, 0, -4));
        for (int cx = (area.getX() >> 4) - 3; cx <= (area.getX() >> 4) + 3; cx++) {
            for (int cz = (area.getZ() >> 4) - 3; cz <= (area.getZ() >> 4) + 3; cz++) {
                c.world.getChunkProvider().provideChunk(cx, cz);
            }
        }
        // The demo's station, relative to her spot (70, 4, 0): facing north (meta 2) as the demo's setblocks.
        input = chest(c, area.add(-2, 0, 2), Blocks.TRAPPED_CHEST);
        Object[][] items = {{Blocks.COBBLESTONE, 16}, {Blocks.DIRT, 16}, {Items.WHEAT, 12}, {Items.BONE, 8}, {Items.IRON_INGOT, 5},
                {Blocks.COBBLESTONE, 16}};
        for (int i = 0; i < items.length; i++) {
            Object o = items[i][0];
            ItemStack s = o instanceof Block ? new ItemStack((Block) o, (Integer) items[i][1]) : new ItemStack((Item) o, (Integer) items[i][1]);
            input.setInventorySlotContents(i, s);
        }
        cobbleChest = chest(c, area.add(2, 0, 2), Blocks.CHEST);
        cobbleChest.setInventorySlotContents(0, new ItemStack(Blocks.COBBLESTONE, 1));
        dirtChest = chest(c, area.add(2, 0, 5), Blocks.CHEST);
        dirtChest.setInventorySlotContents(0, new ItemStack(Blocks.DIRT, 1));
        emptyChest = chest(c, area.add(-2, 0, 5), Blocks.CHEST);

        // As /maiddemo sorter makes her: sugar, a chest in hand, diamond armor, then working on her own.
        maid = Kit.maid(c, master, area.getX() + 0.5, area.getY(), area.getZ() + 0.5);
        maid.maidInventory.setInventorySlotContents(0, new ItemStack(Items.SUGAR, 32));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        maid.maidInventory.setInventorySlotContents(InventoryLittleMaid.handInventoryOffset, new ItemStack(Blocks.CHEST));
        maid.maidInventory.markDirty();
        Kit.tick(maid, 40);
        maid.setLocationAndAngles(area.getX() + 0.5, area.getY(), area.getZ() + 0.5, 0, 0);
        maid.setFreedom(true);
        c.eq(SorterMode.MODE, maid.getMaidModeString(), "a sorter");
        ((SorterMode) maid.jobController.getActiveModeClass()).setInput(input.getPos());
    }

    @Override
    public boolean tick(Check c) throws Exception {
        t++;
        master.setPosition(area.getX() + 0.5, area.getY(), area.getZ() - 3.5);
        if (t % 100 == 0) {
            Kit.log("sorterlive {}: maid {} input cobble {} dirt {}; cobble chest {}, dirt chest {}, empty chest cobble {} dirt {}; carrying cobble {} dirt {}",
                    t, maid.getPositionVector(), count(input, cobble()), count(input, dirt()), count(cobbleChest, cobble()),
                    count(dirtChest, dirt()), count(emptyChest, cobble()), count(emptyChest, dirt()), Kit.count(maid, cobble()),
                    Kit.count(maid, dirt()));
        }
        if (t < TICKS && !(count(input, cobble()) == 0 && count(input, dirt()) == 0 && Kit.count(maid, cobble()) == 0
                && Kit.count(maid, dirt()) == 0)) {
            return false;
        }
        Kit.log("sorterlive: {} ticks", t);
        c.eq(0, count(input, cobble()), "the cobblestone leaves the input");
        c.eq(0, count(input, dirt()), "the dirt leaves the input");
        c.eq(33, count(cobbleChest, cobble()), "cobblestone goes to the cobblestone chest");
        c.eq(17, count(dirtChest, dirt()), "dirt goes to the dirt chest");
        c.eq(0, count(emptyChest, cobble()) + count(emptyChest, dirt()), "none goes to the empty chest");
        maid.setDead();
        Kit.remove(c, master);
        return true;
    }

    private static Item cobble() {
        return Item.getItemFromBlock(Blocks.COBBLESTONE);
    }

    private static Item dirt() {
        return Item.getItemFromBlock(Blocks.DIRT);
    }

    private static TileEntityChest chest(Check c, BlockPos pos, Block block) {
        c.world.setBlockState(pos, block.getStateFromMeta(2), 2);
        return (TileEntityChest) c.world.getTileEntity(pos);
    }

    private static int count(TileEntityChest chest, Item item) {
        int n = 0;
        for (int i = 0; i < chest.getSizeInventory(); i++) {
            ItemStack s = chest.getStackInSlot(i);
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }
}
