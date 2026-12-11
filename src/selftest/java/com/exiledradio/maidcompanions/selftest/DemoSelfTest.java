package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.combat.GuardStance;
import com.exiledradio.maidcompanions.lmr.combat.PatrolStance;
import com.exiledradio.maidcompanions.lmr.jobs.ArchaeologistMode;
import com.exiledradio.maidcompanions.lmr.jobs.BeekeeperMode;
import com.exiledradio.maidcompanions.lmr.jobs.HarpoonerMode;
import com.exiledradio.maidcompanions.lmr.jobs.LancerMode;
import com.exiledradio.maidcompanions.lmr.jobs.MerchantMode;
import com.exiledradio.maidcompanions.lmr.jobs.MinerMode;
import com.exiledradio.maidcompanions.lmr.jobs.PorterMode;
import com.exiledradio.maidcompanions.lmr.jobs.RancherMode;
import com.exiledradio.maidcompanions.lmr.jobs.SorterMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Only on the demo world (its {@code maid:*} functions): presses every button as the server would, checks that each
 * maid arrives with her job, and has each station maid do some of her work. Run by name only ({@code demo}).
 */
final class DemoSelfTest implements SelfTest {

    @Override
    public String name() {
        return "demo";
    }

    @Override
    public void run(Check c) throws Exception {
        MinecraftServer server = c.world.getMinecraftServer();
        if (server.getFunctionManager().getFunction(new ResourceLocation("maid", "build")) == null) {
            c.ok(true, "not the demo world: nothing to check");
            return;
        }
        DemoBuild.load(c.world);
        EntityPlayerMP player = Kit.master(c, "demo", new BlockPos(0, 4, -2));
        try {
            for (String job : new String[] {"fencer", "archer", "medic", "quartermaster", "collector", "lancer", "harpooner", "guard"}) {
                EntityLittleMaid m = press(c, server, "execute @p ~ ~ ~ maiddemo " + job, new BlockPos(0, 4, -2), 40);
                c.ok(m != null, job + ": a maid arrives");
                if (m == null) {
                    continue;
                }
                String mode = m.getMaidModeString();
                if ("lancer".equals(job)) {
                    c.eq(LancerMode.MODE, mode, "lancer: her job");
                } else if ("harpooner".equals(job)) {
                    c.eq(HarpoonerMode.MODE, mode, "harpooner: her job");
                } else if ("guard".equals(job)) {
                    c.ok(GuardStance.guarding(m), "guard: she guards (" + mode + ")");
                }
                Kit.log("demo {}: {} {}", job, m.getCustomNameTag(), mode);
                m.setDead();
            }
            EntityLittleMaid patrol = press(c, server, "function maid:patrol", new BlockPos(0, 4, 18), 0);
            c.ok(patrol != null && PatrolStance.patrolling(patrol), "patrol: she patrols the arena");

            // Harvester: ripe wheat, wart, cocoa, a melon and a pumpkin.
            EntityLittleMaid m = press(c, server, "function maid:harvester", new BlockPos(30, 4, -1), 0);
            c.eq("Farmer", m == null ? null : m.getMaidModeString(), "harvester: a farmer");
            work(m, 1500);
            int done = 0;
            done += c.world.getBlockState(new BlockPos(28, 4, 7)).getBlock() != Blocks.MELON_BLOCK ? 1 : 0;
            done += c.world.getBlockState(new BlockPos(32, 4, 7)).getBlock() != Blocks.PUMPKIN ? 1 : 0;
            done += meta(c, new BlockPos(30, 4, 7)) < 8 ? 1 : 0;
            for (int x = 27; x <= 33; x++) {
                if (meta(c, new BlockPos(x, 4, 0)) < 3) {
                    done++;
                    break;
                }
            }
            Kit.log("demo harvester: {} of 4 kinds harvested, maid at {}", done, m == null ? null : m.getPosition());
            c.ok(done >= 3, "harvester: she harvests the station (" + done + " of 4 kinds)");

            m = press(c, server, "function maid:rancher", new BlockPos(40, 4, 1), 0);
            c.eq(RancherMode.MODE, m == null ? null : m.getMaidModeString(), "rancher: her job");
            work(m, 800);
            int love = 0;
            for (EntityAnimal a : c.world.getEntitiesWithinAABB(EntityAnimal.class, new AxisAlignedBB(36, 3, -1, 45, 8, 9))) {
                love += a.isInLove() ? 1 : 0;
            }
            c.ok(love >= 2, "rancher: she feeds animals to breed (" + love + " in love)");

            c.ok(String.valueOf(c.world.getBlockState(new BlockPos(48, 3, 4)).getBlock().getRegistryName()).endsWith(":campfire"), "beekeeper: a campfire below the hive");
            m = press(c, server, "function maid:beekeeper", new BlockPos(50, 4, 1), 0);
            c.eq(BeekeeperMode.MODE, m == null ? null : m.getMaidModeString(), "beekeeper: her job");
            Item honey = Item.getByNameOrId("buzzybeesbackport:honey_bottle");
            work(m, 800);
            c.ok(m != null && honey != null && Kit.count(m, honey) > 0, "beekeeper: she bottles honey");

            m = press(c, server, "function maid:archaeologist", new BlockPos(60, 4, -1), 0);
            c.eq(ArchaeologistMode.MODE, m == null ? null : m.getMaidModeString(), "archaeologist: her job");
            Block sus = Block.getBlockFromName("trailsandtalesbackport:suspicious_sand");
            for (int t = 0; t < 2000 && m != null && count(c, sus, 57, 3, 1, 63, 3, 6) == 5; t++) {
                c.world.getWorldInfo().setWorldTotalTime(c.world.getTotalWorldTime() + 1);
                m.onUpdate();
            }
            c.ok(count(c, sus, 57, 3, 1, 63, 3, 6) < 5, "archaeologist: she brushes out suspicious sand");

            m = press(c, server, "function maid:sorter", new BlockPos(70, 4, 0), 0);
            c.eq(SorterMode.MODE, m == null ? null : m.getMaidModeString(), "sorter: her job");
            c.eq(new BlockPos(68, 4, 2), m == null ? null : ((SorterMode) m.jobController.getActiveModeClass()).input(), "sorter: the trapped chest is her input");
            work(m, 1500);
            int cobble = items(c, new BlockPos(72, 4, 2), Item.getItemFromBlock(Blocks.COBBLESTONE));
            c.ok(cobble > 1, "sorter: cobblestone goes to the cobblestone chest (" + cobble + ")");

            m = press(c, server, "function maid:merchant", new BlockPos(80, 4, 2), 0);
            c.eq(MerchantMode.MODE, m == null ? null : m.getMaidModeString(), "merchant: her job");
            int before = emeralds(m);
            work(m, 800);
            int after = emeralds(m);
            c.ok(after > before, "merchant: she sells to the villager (" + before + " -> " + after + " emeralds)");

            m = press(c, server, "function maid:miner", new BlockPos(108, 4, -2), 0);
            c.eq(MinerMode.MODE, m == null ? null : m.getMaidModeString(), "miner: her job");
            c.ok(m != null && ((MinerMode) m.jobController.getActiveModeClass()).stripping(), "miner: she starts strip mining");
            work(m, 600);
            c.ok(c.world.isAirBlock(new BlockPos(108, 4, 0)) && c.world.isAirBlock(new BlockPos(108, 5, 0)), "miner: she digs into the stone");

            m = press(c, server, "function maid:porter", new BlockPos(16, 4, 2), 0);
            c.ok(String.valueOf(c.world.getBlockState(new BlockPos(18, 4, 2)).getBlock().getRegistryName()).endsWith(":barrel"), "porter: her barrel");
            c.eq(PorterMode.MODE, m == null ? null : m.getMaidModeString(), "porter: her job");
            c.eq(new BlockPos(18, 4, 2), m == null ? null : ((PorterMode) m.jobController.getActiveModeClass()).dropoff(), "porter: the barrel is her drop-off");
            EntityLittleMaid worker = press(c, server, "", new BlockPos(17, 4, 22), 0);
            c.ok(worker != null && "Worker".equals(worker.getCustomNameTag()) && worker.isFreedom(), "porter: a full worker 20 blocks south");
            for (EntityLittleMaid each : c.world.getEntitiesWithinAABB(EntityLittleMaid.class, new AxisAlignedBB(-20, 0, -20, 140, 20, 40))) {
                each.setDead();
            }
        } finally {
            Kit.remove(c, player);
        }
    }

    /** Runs a button's command from the server console, then finds the maid it made near {@code at}. */
    private static EntityLittleMaid press(Check c, MinecraftServer server, String command, BlockPos at, int ticks) {
        int r = server.getCommandManager().executeCommand(server, command);
        StringBuilder all = new StringBuilder();
        for (EntityLittleMaid m : c.world.getEntitiesWithinAABB(EntityLittleMaid.class, new AxisAlignedBB(-30, 0, -30, 140, 30, 40))) {
            all.append(m.getCustomNameTag()).append(m.isDead ? "(dead)" : "").append('@').append(m.getPosition()).append(' ');
        }
        Kit.log("demo press '{}' -> {}; maids: {}", command, r, all);
        List<EntityLittleMaid> maids = c.world.getEntitiesWithinAABB(EntityLittleMaid.class, new AxisAlignedBB(at).grow(4));
        EntityLittleMaid found = null;
        for (EntityLittleMaid m : maids) {
            if (!m.isDead && (found == null || m.ticksExisted < found.ticksExisted)) {
                found = m;
            }
        }
        if (found != null) {
            Kit.tick(found, ticks);
        }
        return found;
    }

    private static int emeralds(EntityLittleMaid m) {
        if (m == null) {
            return 0;
        }
        ItemStack hand = m.maidInventory.getStackInSlot(net.blacklab.lmr.inventory.InventoryLittleMaid.handInventoryOffset);
        return Kit.count(m, Items.EMERALD) + (hand.getItem() == Items.EMERALD ? hand.getCount() : 0);
    }

    private static void work(EntityLittleMaid maid, int updates) {
        if (maid != null) {
            Kit.tick(maid, updates);
        }
    }

    private static int meta(Check c, BlockPos p) {
        IBlockState s = c.world.getBlockState(p);
        return s.getBlock().getMetaFromState(s);
    }

    private static int count(Check c, Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        int n = 0;
        for (BlockPos p : BlockPos.getAllInBox(new BlockPos(x0, y0, z0), new BlockPos(x1, y1, z1))) {
            n += c.world.getBlockState(p).getBlock() == block ? 1 : 0;
        }
        return n;
    }

    private static int items(Check c, BlockPos pos, Item item) {
        IInventory inv = (IInventory) c.world.getTileEntity(pos);
        int n = 0;
        for (int i = 0; inv != null && i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            n += s.getItem() == item ? s.getCount() : 0;
        }
        return n;
    }
}
