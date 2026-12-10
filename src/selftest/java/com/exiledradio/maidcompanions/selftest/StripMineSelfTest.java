package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.jobs.MinerMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * Miner strip mining: in solid stone, her master sneak-right-clicks her with a pickaxe facing south, and she digs a
 * 9-long main tunnel with 3-long branches every 3 blocks; she keeps the coal she uncovers and leaves the cobblestone,
 * puts a torch on the wall at 8, stops a branch short of lava, and finishes on her own. A sneak-click with an empty
 * hand stops her.
 */
final class StripMineSelfTest implements SelfTest {

    @Override
    public String name() {
        return "stripmine";
    }

    @Override
    public void run(Check c) throws Exception {
        int length = ModConfig.miner.tunnelLength;
        int branch = ModConfig.miner.branchLength;
        boolean torches = ModConfig.miner.torches;
        ModConfig.miner.tunnelLength = 9;
        ModConfig.miner.branchLength = 3;
        ModConfig.miner.torches = true;
        BlockPos a = c.area();
        // Solid stone x 0..10, y 100..103, z 1..13; she starts in a 1x2 pocket at x 4, z 2, digging south (+z).
        c.fill(a.add(0, 0, 1), a.add(10, 3, 13), Blocks.STONE.getDefaultState());
        BlockPos start = a.add(4, 0, 2);
        c.world.setBlockToAir(start);
        c.world.setBlockToAir(start.up());
        BlockPos coal1 = a.add(5, 0, 6);
        BlockPos coal2 = a.add(6, 0, 6);
        c.world.setBlockState(coal1, Blocks.COAL_ORE.getDefaultState());
        c.world.setBlockState(coal2, Blocks.COAL_ORE.getDefaultState());
        // Lava past the end of the east branch at z 11: its last block touches it.
        BlockPos lava = a.add(8, 0, 11);
        c.world.setBlockState(lava, Blocks.LAVA.getDefaultState(), 2 | 16);
        EntityPlayerMP master = Kit.master(c, "stripmine", a.add(4, 0, 0));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
            Kit.hand(maid, new ItemStack(Items.IRON_PICKAXE), 40);
            c.eq(MinerMode.MODE, maid.getMaidModeString(), "a pickaxe makes her a miner");
            MinerMode job = (MinerMode) maid.jobController.getActiveModeClass();
            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Blocks.TORCH, 4));
            maid.maidInventory.markDirty();
            maid.setPositionAndUpdate(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);

            master.rotationYaw = 0.0F;
            master.setSneaking(true);
            boolean took = job.preInteract(master, new ItemStack(Items.STONE_PICKAXE));
            master.setSneaking(false);
            c.ok(took, "a sneak-click with a pickaxe is hers");
            c.ok(job.stripping(), "she starts a strip mine");
            c.eq(start, job.stripStart(), "it starts where she stands");
            c.ok(maid.isFreedom(), "she goes free to dig it");

            NBTTagCompound nbt = new NBTTagCompound();
            job.writeEntityToNBT(nbt);
            job.readEntityFromNBT(nbt);
            c.eq(start, job.stripStart(), "the strip mine is saved with her");

            int t = 0;
            for (; t < 12000 && job.stripping(); t++) {
                maid.onUpdate();
                if (!maid.isFreedom()) {
                    break;
                }
            }
            ItemStack pick = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
            int mainOpen = 0;
            for (int z = 3; z <= 11; z++) {
                mainOpen += open(c, a.add(4, 0, z)) ? 1 : 0;
                mainOpen += open(c, a.add(4, 1, z)) ? 1 : 0;
            }
            int westOpen = 0;
            for (int x = 1; x <= 3; x++) {
                westOpen += open(c, a.add(x, 0, 5)) && open(c, a.add(x, 1, 5)) ? 1 : 0;
            }
            Kit.log("stripmine: {} ticks, stripping {}, main open {}/18, west branch {}/3, coal {}, cobble {}, torches {}, pick damage {}, maid at {}",
                    t, job.stripping(), mainOpen, westOpen, Kit.count(maid, Items.COAL), Kit.count(maid, item(Blocks.COBBLESTONE)),
                    Kit.count(maid, item(Blocks.TORCH)), pick.getItemDamage(), maid.getPosition());
            c.ok(!job.stripping(), "she finishes the strip mine");
            c.eq(18, mainOpen, "she digs the 2-high main tunnel");
            c.eq(3, westOpen, "she digs the side branches");
            c.ok(open(c, a.add(5, 0, 11)) && open(c, a.add(6, 0, 11)), "she digs the east branch up to the lava");
            c.eq(Blocks.STONE, c.world.getBlockState(a.add(7, 0, 11)).getBlock(), "she leaves the block touching lava");
            c.ok(c.world.getBlockState(lava).getMaterial().isLiquid(), "the lava stays shut in");
            c.eq(Blocks.STONE, c.world.getBlockState(a.add(4, 0, 12)).getBlock(), "she stops at the tunnel's length");
            c.ok(c.world.isAirBlock(coal1) && c.world.isAirBlock(coal2), "she mines the coal she uncovers");
            c.ok(Kit.count(maid, Items.COAL) >= 2, "she keeps the coal");
            c.eq(0, Kit.count(maid, item(Blocks.COBBLESTONE)), "she doesn't keep the cobblestone");
            c.ok(cobbleOnGround(c, a) > 0, "the cobblestone stays in the tunnel");
            c.eq(Blocks.TORCH, c.world.getBlockState(a.add(4, 1, 10)).getBlock(), "a torch on the wall 8 blocks in");
            c.eq(3, Kit.count(maid, item(Blocks.TORCH)), "one torch used");
            c.ok(pick.getItemDamage() > 20, "her pickaxe wears");

            // A sneak-click with an empty hand stops a strip mine.
            master.setSneaking(true);
            job.preInteract(master, new ItemStack(Items.STONE_PICKAXE));
            c.ok(job.stripping(), "she starts again");
            job.preInteract(master, ItemStack.EMPTY);
            master.setSneaking(false);
            c.ok(!job.stripping(), "an empty-hand sneak-click stops her");
            maid.setDead();
        } finally {
            Kit.remove(c, master);
            ModConfig.miner.tunnelLength = length;
            ModConfig.miner.branchLength = branch;
            ModConfig.miner.torches = torches;
        }
    }

    private static boolean open(Check c, BlockPos p) {
        return !c.world.getBlockState(p).getMaterial().blocksMovement();
    }

    private static int cobbleOnGround(Check c, BlockPos a) {
        int n = 0;
        for (EntityItem e : c.world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(a, a.add(11, 4, 14)))) {
            if (e.getItem().getItem() == item(Blocks.COBBLESTONE)) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    private static Item item(Block b) {
        return Item.getItemFromBlock(b);
    }
}
