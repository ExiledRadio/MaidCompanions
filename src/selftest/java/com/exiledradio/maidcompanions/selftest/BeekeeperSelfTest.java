package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.compat.BuzzyBees;
import com.exiledradio.maidcompanions.lmr.jobs.BeekeeperMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * The Beekeeper (Buzzy Bees Backport). Without the mod, a glass bottle picks no job. With it: a bottle makes her a
 * beekeeper; she leaves an unsmoked full hive; she walks to a smoked one and bottles its honey, keeping the bottle in
 * her hand; with no spare bottle she shears honeycomb; a hive that isn't full is left.
 */
final class BeekeeperSelfTest implements SelfTest {

    @Override
    public String name() {
        return "beekeeper";
    }

    private static void honey(Check c, BlockPos hive, int level) throws Exception {
        TileEntity te = c.world.getTileEntity(hive);
        te.getClass().getMethod("setHoneyLevel", int.class).invoke(te, level);
    }

    private static Block block(String id) {
        ResourceLocation rl = new ResourceLocation(id);
        return ForgeRegistries.BLOCKS.containsKey(rl) ? ForgeRegistries.BLOCKS.getValue(rl) : null;
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "beekeeper", area.add(10, 0, 10));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.GLASS_BOTTLE, 2), 40);
            if (!BuzzyBees.ready()) {
                c.ok(!BeekeeperMode.MODE.equals(maid.getMaidModeString()),
                        "without Buzzy Bees a glass bottle makes no beekeeper (" + maid.getMaidModeString() + ")");
                maid.setDead();
                return;
            }
            c.eq(BeekeeperMode.MODE, maid.getMaidModeString(), "a glass bottle makes her a beekeeper");

            Block hiveBlock = block(BuzzyBees.MOD_ID + ":beehive");
            BlockPos hive = area.add(13, 3, 12);
            c.world.setBlockState(hive, hiveBlock.getDefaultState(), 2);
            honey(c, hive, 5);
            c.eq(5, BuzzyBees.honeyLevel(c.world, hive), "a full hive");
            c.ok(!BeekeeperMode.ready(maid, c.world, hive, c.world.getBlockState(hive)), "with no smoke she leaves it");

            Block campfire = block("villagerbackport:campfire");
            if (campfire == null) {
                campfire = block("backportcore:campfire");
            }
            c.world.setBlockState(hive.down(3), campfire.getDefaultState(), 2);
            c.ok(BuzzyBees.smoked(c.world, hive), "a campfire below smokes it (" + c.world.getBlockState(hive.down(3)) + ")");

            Item honey = Registries.item(BuzzyBees.MOD_ID + ":honey_bottle");
            for (int t = 0; t < 400 && Kit.count(maid, honey) == 0; t++) {
                maid.onUpdate();
            }
            Kit.log("beekeeper: maid at {}, honey {}, level {}", maid.getPosition(), Kit.count(maid, honey), BuzzyBees.honeyLevel(c.world, hive));
            c.eq(1, Kit.count(maid, honey), "she walks to the smoked hive and bottles its honey");
            c.eq(0, BuzzyBees.honeyLevel(c.world, hive), "the hive is emptied");
            ItemStack hand = maid.maidInventory.getStackInSlot(net.blacklab.lmr.inventory.InventoryLittleMaid.handInventoryOffset);
            c.ok(hand.getItem() == Items.GLASS_BOTTLE && hand.getCount() == 1, "the bottle in her hand stays (" + hand + ")");
            c.eq(BeekeeperMode.MODE, maid.getMaidModeString(), "and she is still a beekeeper");

            // No spare bottle now: shears from her inventory.
            honey(c, hive, 4);
            c.ok(!BeekeeperMode.ready(maid, c.world, hive, c.world.getBlockState(hive)), "a hive not yet full is left");
            honey(c, hive, 5);
            c.ok(!BeekeeperMode.ready(maid, c.world, hive, c.world.getBlockState(hive)), "with one bottle and no shears she can't take it");
            maid.maidInventory.setInventorySlotContents(3, new ItemStack(Items.SHEARS));
            maid.maidInventory.markDirty();
            c.ok(BeekeeperMode.harvest(maid, hive), "with shears she can");
            Item comb = Registries.item(BuzzyBees.MOD_ID + ":honeycomb");
            c.eq(3, Kit.count(maid, comb), "3 honeycombs");
            c.eq(1, maid.maidInventory.getStackInSlot(3).getItemDamage(), "the shears wear");
            c.ok(maid.jobController.isCancelPutChestItemStack(new ItemStack(Items.SHEARS), 3), "the porter leaves her shears");

            // needsCampfire off: an unsmoked hive is fine, and no bee turns on anyone.
            c.world.setBlockToAir(hive.down(3));
            honey(c, hive, 5);
            boolean was = ModConfig.beekeeper.needsCampfire;
            ModConfig.beekeeper.needsCampfire = false;
            try {
                c.ok(BeekeeperMode.harvest(maid, hive), "with needsCampfire off she takes honey from an unsmoked hive");
            } finally {
                ModConfig.beekeeper.needsCampfire = was;
            }
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
