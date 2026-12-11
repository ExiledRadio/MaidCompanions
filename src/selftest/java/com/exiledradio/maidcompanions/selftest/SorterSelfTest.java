package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.SorterMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/**
 * The Sorter: a chest makes her a sorter; her master sneak-clicks a chest holding a chest and it becomes her input;
 * she carries 20 cobblestone into the empty chest and 5 dirt into the chest that already holds dirt, and the input
 * ends empty.
 */
final class SorterSelfTest implements SelfTest {

    @Override
    public String name() {
        return "sorter";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "sorter", area.add(8, 0, 4));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, area.getY(), area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Blocks.CHEST), 40);
            c.eq(SorterMode.MODE, maid.getMaidModeString(), "a chest makes her a sorter");
            SorterMode job = (SorterMode) maid.jobController.getActiveModeClass();

            BlockPos in = area.add(8, 0, 6);
            BlockPos empty = area.add(13, 0, 9);
            BlockPos dirt = area.add(3, 0, 9);
            TileEntityChest input = chest(c, in, Blocks.CHEST);
            // With Tricky Trials the empty one is a copper chest: the golem's own chest counts too.
            net.minecraft.block.Block copper = net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.getValue(
                    new net.minecraft.util.ResourceLocation("trickytrialsbackport", "copper_chest"));
            boolean hasCopper = copper != null && copper != Blocks.AIR;
            TileEntityChest a = chest(c, empty, hasCopper ? copper : Blocks.CHEST);
            Kit.log("sorter: output A is {}", a.getClass().getName());
            TileEntityChest b = chest(c, dirt, Blocks.CHEST);
            // An empty chest nearer the input than the dirt chest: dirt still goes where dirt is.
            TileEntityChest near = chest(c, area.add(10, 0, 6), Blocks.CHEST);
            // Dirt first: the empty chest is nearer, but the dirt chest wins.
            input.setInventorySlotContents(0, new ItemStack(Blocks.DIRT, 5));
            input.setInventorySlotContents(1, new ItemStack(Blocks.COBBLESTONE, 20));
            b.setInventorySlotContents(4, new ItemStack(Blocks.DIRT, 1));

            // Showing her the input: sneak-right-click it holding a chest.
            master.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Blocks.CHEST));
            master.setSneaking(true);
            PlayerInteractEvent.RightClickBlock click = new PlayerInteractEvent.RightClickBlock(master, EnumHand.MAIN_HAND, in, EnumFacing.UP,
                    new Vec3d(in.getX() + 0.5, in.getY() + 1, in.getZ() + 0.5));
            boolean cancelled = MinecraftForge.EVENT_BUS.post(click);
            master.setSneaking(false);
            c.ok(cancelled, "the click is hers, no chest placed");
            c.eq(in, job.input(), "the shown chest is her input");

            Item cobble = Item.getItemFromBlock(Blocks.COBBLESTONE);
            int t = 0;
            boolean lidUp = false;
            for (; t < 3000 && !(isEmpty(input) && count(a, cobble) + count(near, cobble) == 20
                    && count(b, Item.getItemFromBlock(Blocks.DIRT)) == 6); t++) {
                maid.onUpdate();
                lidUp |= input.numPlayersUsing > 0 || b.numPlayersUsing > 0;
            }
            Kit.log("sorter: {} ticks, maid at {}, input empty {}, A cobble {} dirt {}, B dirt {} cobble {}", t, maid.getPosition(), isEmpty(input),
                    count(a, Item.getItemFromBlock(Blocks.COBBLESTONE)), count(a, Item.getItemFromBlock(Blocks.DIRT)),
                    count(b, Item.getItemFromBlock(Blocks.DIRT)), count(b, Item.getItemFromBlock(Blocks.COBBLESTONE)));
            c.ok(isEmpty(input), "she empties the input");
            c.eq(20, count(a, cobble) + count(near, cobble), "cobblestone goes to an empty chest");
            c.eq(0, count(a, Item.getItemFromBlock(Blocks.DIRT)) + count(near, Item.getItemFromBlock(Blocks.DIRT)),
                    "no dirt in an empty chest while one holds dirt");
            c.ok(lidUp, "she opens the chests she works at (their lids rise)");
            c.eq(0, input.numPlayersUsing + b.numPlayersUsing + near.numPlayersUsing, "and closes them again");
            c.eq(6, count(b, Item.getItemFromBlock(Blocks.DIRT)), "dirt goes to the chest that holds dirt");
            c.eq(0, count(b, Item.getItemFromBlock(Blocks.COBBLESTONE)), "no cobblestone in the dirt chest");
            c.eq(0, Kit.count(maid, Item.getItemFromBlock(Blocks.COBBLESTONE)) + Kit.count(maid, Item.getItemFromBlock(Blocks.DIRT)),
                    "she carries nothing left over");

            // Saved and loaded, she remembers her input.
            net.minecraft.nbt.NBTTagCompound nbt = new net.minecraft.nbt.NBTTagCompound();
            job.writeEntityToNBT(nbt);
            job.setInput(null);
            job.readEntityFromNBT(nbt);
            c.eq(in, job.input(), "her input survives a save");
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }

    private static TileEntityChest chest(Check c, BlockPos pos, net.minecraft.block.Block block) {
        c.world.setBlockState(pos, block.getDefaultState(), 2);
        return (TileEntityChest) c.world.getTileEntity(pos);
    }

    private static boolean isEmpty(TileEntityChest chest) {
        return chest.isEmpty();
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
