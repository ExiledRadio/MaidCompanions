package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.PorterMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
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
 * Live, up to 60 real seconds: the Porter's delivery run. Her master sneak-clicks a chest holding a chest minecart: it
 * is her drop-off. A maid working on her own 20 blocks off has a full inventory of cobblestone (and her sugar); a
 * Miner keeps her torches. The Porter fetches the cobblestone and puts all 17 stacks in the chest; the worker keeps
 * her sugar.
 */
final class PorterLiveTest implements LiveTest {

    static final int TICKS = 1200;

    private EntityPlayerMP master;
    private EntityLittleMaid porter;
    private EntityLittleMaid worker;
    private TileEntityChest chest;
    private int t;
    private int delivered0;
    private int loads0;

    @Override
    public String name() {
        return "porterlive";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area().add(4, 0, 4);
        for (int cx = (area.getX() >> 4) - 3; cx <= (area.getX() >> 4) + 4; cx++) {
            for (int cz = (area.getZ() >> 4) - 3; cz <= (area.getZ() >> 4) + 4; cz++) {
                c.world.getChunkProvider().provideChunk(cx, cz);
            }
        }
        master = Kit.master(c, "porterlive", area.add(2, 0, 2));
        BlockPos at = area.add(2, 0, 0);
        c.world.setBlockState(at, Blocks.CHEST.getDefaultState(), 2);
        chest = (TileEntityChest) c.world.getTileEntity(at);

        porter = Kit.maid(c, master, area.getX() + 0.5, area.getY(), area.getZ() + 2.5);
        Kit.hand(porter, new ItemStack(Items.CHEST_MINECART), 40);
        c.eq(PorterMode.MODE, porter.getMaidModeString(), "a chest minecart makes her a porter");

        // Showing her the drop-off: sneak-right-click it holding a chest minecart.
        master.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.CHEST_MINECART));
        master.setSneaking(true);
        boolean cancelled = MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(master, EnumHand.MAIN_HAND, at, EnumFacing.UP,
                new Vec3d(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5)));
        master.setSneaking(false);
        PorterMode job = (PorterMode) porter.jobController.getActiveModeClass();
        c.ok(cancelled, "the click is hers, no minecart placed");
        c.eq(at, job.dropoff(), "the shown chest is her drop-off");
        porter.setFreedom(true);
        porter.setPosition(area.getX() + 0.5, area.getY(), area.getZ() + 2.5);

        // A maid working on her own, 20 blocks off, full: her sugar and 17 stacks of cobblestone.
        worker = Kit.maid(c, master, area.getX() + 20.5, area.getY(), area.getZ() + 2.5);
        worker.maidInventory.setInventorySlotContents(0, new ItemStack(Items.SUGAR, 16));
        for (int i = 1; i < 18; i++) {
            worker.maidInventory.setInventorySlotContents(i, new ItemStack(Blocks.COBBLESTONE, 64));
        }
        worker.maidInventory.markDirty();
        // On her own, out where she works: a following maid this far from her master would join him.
        worker.setFreedom(true);
        worker.setPosition(area.getX() + 20.5, area.getY(), area.getZ() + 2.5);
        worker.setHomePosAndDistance(worker.getPosition(), 4);

        // A Miner's torches are hers.
        EntityLittleMaid miner = Kit.maid(c, master, area.getX() + 4.5, area.getY(), area.getZ() + 8.5);
        Kit.hand(miner, new ItemStack(Items.IRON_PICKAXE), 40);
        c.ok(!PorterMode.spareFor(miner, new ItemStack(Blocks.TORCH, 64), 0), "a Miner keeps her torches");
        c.ok(PorterMode.spareFor(miner, new ItemStack(Blocks.COBBLESTONE, 64), 1), "but not her cobblestone");
        c.ok(!PorterMode.spareFor(worker, new ItemStack(Items.SUGAR, 16), 0), "nobody hands over her sugar");
        miner.setDead();
        delivered0 = PorterMode.delivered;
        loads0 = PorterMode.loads;
    }

    @Override
    public boolean tick(Check c) throws Exception {
        t++;
        Item cobble = Item.getItemFromBlock(Blocks.COBBLESTONE);
        int inChest = count(chest, cobble);
        if (t % 100 == 0) {
            Kit.log("porterlive {}: porter at {} carrying {}, worker cobble {}, chest {}", t, porter.getPosition(), Kit.count(porter, cobble),
                    Kit.count(worker, cobble), inChest);
        }
        if (t < TICKS && inChest < 17 * 64) {
            return false;
        }
        Kit.log("porterlive: {} ticks, delivered {}, loads {}", t, PorterMode.delivered - delivered0, PorterMode.loads);
        // Live tests tick together: her run may have ended while an earlier one was still going.
        c.ok(PorterMode.loads > loads0, "a real run: she fetched the load from the worker herself");
        c.eq(17 * 64, inChest, "all the worker's cobblestone ends in the drop-off");
        c.eq(0, Kit.count(worker, cobble), "the worker is emptied");
        c.eq(16, Kit.count(worker, Items.SUGAR), "and keeps her sugar");
        c.eq(0, chest.numPlayersUsing, "the lid is closed again");
        porter.setDead();
        worker.setDead();
        Kit.remove(c, master);
        return true;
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
