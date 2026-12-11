package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.jobs.MinerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

/**
 * The Miner: a pickaxe makes her a miner; in a closed stone room, her master breaks into an iron vein and she mines
 * the other 5 blocks of it (not the coal touching it, not the stone), takes the ore, and her pickaxe wears by 5; in the
 * dark she puts down a torch; with a stone pickaxe she leaves a diamond vein alone.
 */
final class MinerSelfTest implements SelfTest {

    @Override
    public String name() {
        return "miner";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        // A closed room: walls x/z 3..15, y 100..104, roof at 105; inside 4..14 x 4..14, 5 high.
        c.fill(area.add(3, 0, 3), area.add(15, 5, 15), Blocks.STONE.getDefaultState());
        c.fill(area.add(4, 0, 4), area.add(14, 4, 14), Blocks.AIR.getDefaultState());
        EntityPlayerMP master = Kit.master(c, "miner", area.add(6, 0, 6));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 7.5, area.getY(), area.getZ() + 7.5);
            Kit.hand(maid, new ItemStack(Items.IRON_PICKAXE), 40);
            c.eq(MinerMode.MODE, maid.getMaidModeString(), "a pickaxe makes her a miner");
            MinerMode job = (MinerMode) maid.jobController.getActiveModeClass();
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Blocks.TORCH, 4));

            BlockPos origin = area.add(8, 0, 10);
            BlockPos[] rest = {area.add(9, 0, 10), area.add(9, 1, 10), area.add(10, 0, 10), area.add(10, 0, 11), area.add(11, 0, 12)};
            BlockPos coal = area.add(7, 0, 11);
            c.world.setBlockState(origin, Blocks.IRON_ORE.getDefaultState());
            for (BlockPos p : rest) {
                c.world.setBlockState(p, Blocks.IRON_ORE.getDefaultState());
            }
            c.world.setBlockState(coal, Blocks.COAL_ORE.getDefaultState());

            // Her master breaks the first block of the vein.
            boolean refused = MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.world, origin, Blocks.IRON_ORE.getDefaultState(), master));
            c.world.setBlockToAir(origin);
            c.ok(!refused, "the break goes through");
            c.eq(5, job.vein().size(), "she takes the other 5 blocks of the vein");

            int t = 0;
            for (; t < 2000 && !job.vein().isEmpty(); t++) {
                maid.onUpdate();
            }
            int left = 0;
            for (BlockPos p : rest) {
                if (c.world.getBlockState(p).getBlock() == Blocks.IRON_ORE) {
                    left++;
                }
            }
            ItemStack pick = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
            Kit.log("miner: {} ticks, left {}, iron ore {}, pick damage {}, torches {}, maid at {}", t, left, mined(maid),
                    pick.getItemDamage(), Kit.count(maid, item(Blocks.TORCH)), maid.getPosition());
            c.eq(0, left, "she mines the vein");
            c.eq(Blocks.COAL_ORE, c.world.getBlockState(coal).getBlock(), "the coal touching it stays");
            c.eq(Blocks.STONE, c.world.getBlockState(area.add(3, 0, 10)).getBlock(), "the stone stays");
            // Iron ore, or raw iron where Caves & Cliffs Backport changes the drop.
            c.eq(5, mined(maid), "she takes what the ore drops");
            c.eq(5, pick.getItemDamage(), "her pickaxe wears by one a block");

            // The room is dark: she lights it.
            for (int i = 0; i < 100 && Kit.count(maid, item(Blocks.TORCH)) == 4; i++) {
                maid.onUpdate();
            }
            c.ok(Kit.count(maid, item(Blocks.TORCH)) < 4, "she puts down a torch in the dark");

            // A stone pickaxe can't harvest diamond: the vein stays.
            Kit.hand(maid, new ItemStack(Items.STONE_PICKAXE), 20);
            BlockPos d1 = area.add(12, 0, 6);
            BlockPos d2 = area.add(12, 1, 6);
            c.world.setBlockState(d1, Blocks.DIAMOND_ORE.getDefaultState());
            c.world.setBlockState(d2, Blocks.DIAMOND_ORE.getDefaultState());
            MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.world, d1, Blocks.DIAMOND_ORE.getDefaultState(), master));
            c.world.setBlockToAir(d1);
            Kit.tick(maid, 300);
            c.eq(Blocks.DIAMOND_ORE, c.world.getBlockState(d2).getBlock(), "a stone pickaxe leaves diamond ore alone");
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }

    /** Everything in her main inventory but the torches. */
    private static int mined(EntityLittleMaid maid) {
        int n = 0;
        for (int i = 0; i < InventoryLittleMaid.maxInventorySize; i++) {
            ItemStack s = maid.maidInventory.getStackInSlot(i);
            if (!s.isEmpty() && s.getItem() != item(Blocks.TORCH)) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static Item item(Block b) {
        return Item.getItemFromBlock(b);
    }
}
