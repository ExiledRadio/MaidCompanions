package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.compat.TrailsAndTales;
import com.exiledradio.maidcompanions.lmr.jobs.ArchaeologistMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * The Archaeologist (Trails &amp; Tales Backport): without the mod the job is missing; with it, a brush makes her an
 * archaeologist, she walks to suspicious sand holding a diamond, brushes it out (it turns to sand), takes the diamond,
 * and the brush wears by one.
 */
final class ArchaeologistSelfTest implements SelfTest {

    @Override
    public String name() {
        return "archaeologist";
    }

    @Override
    public void run(Check c) throws Exception {
        Item brush = Registries.item(TrailsAndTales.MOD_ID + ":brush");
        if (brush == null || !TrailsAndTales.ready()) {
            c.ok(!TrailsAndTales.ready(), "Trails & Tales not installed: no Archaeologist job");
            return;
        }
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "archaeologist", area.add(10, 0, 10));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(brush), 40);
            c.eq(ArchaeologistMode.MODE, maid.getMaidModeString(), "a brush makes her an archaeologist");

            Block sus = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(TrailsAndTales.MOD_ID, "suspicious_sand"));
            BlockPos at = area.add(13, -1, 12);
            c.world.setBlockState(at, sus.getDefaultState(), 2);
            TileEntity tile = c.world.getTileEntity(at);
            tile.getClass().getMethod("setItem", ItemStack.class).invoke(tile, new ItemStack(Items.DIAMOND));

            // The world clock stands still while the test runs; brushing keeps its pace by it.
            for (int t = 0; t < 800 && c.world.getBlockState(at).getBlock() == sus; t++) {
                c.world.getWorldInfo().setWorldTotalTime(c.world.getTotalWorldTime() + 1);
                maid.onUpdate();
            }
            Kit.log("archaeologist: maid at {}, block {}, diamonds {}", maid.getPosition(), c.world.getBlockState(at), Kit.count(maid, Items.DIAMOND));
            c.eq(Blocks.SAND, c.world.getBlockState(at).getBlock(), "she brushes the suspicious sand out");
            c.eq(1, Kit.count(maid, Items.DIAMOND), "and takes what it held");
            ItemStack held = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
            c.ok(held.getItem() == brush && held.getItemDamage() == 1, "the brush wears by one (" + held + ")");
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
