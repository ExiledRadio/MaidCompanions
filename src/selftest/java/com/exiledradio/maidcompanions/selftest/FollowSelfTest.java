package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.Hooks;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Following maids go with their master: a long jump in the overworld takes a following maid along and leaves a waiting
 * one, and a change to the Nether moves her there with her contract, job and inventory, while a maid too far away
 * stays.
 */
final class FollowSelfTest implements SelfTest {

    @Override
    public String name() {
        return "follow";
    }

    private static void playerTick(EntityPlayerMP p) {
        Hooks.follow.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
    }

    private static void serverTick() {
        Hooks.follow.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "follow", area.add(8, 0, 8));
        try {
            EntityLittleMaid near = Kit.maid(c, master, area.getX() + 10.5, 100, area.getZ() + 8.5);
            EntityLittleMaid waiting = Kit.maid(c, master, area.getX() + 6.5, 100, area.getZ() + 8.5);
            waiting.setMaidWait(true);
            EntityLittleMaid far = Kit.maid(c, master, area.getX() + 30.5, 100, area.getZ() + 30.5);
            near.maidInventory.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 5));
            Kit.hand(near, new ItemStack(Items.DIAMOND_SWORD), 20);

            // A jump within the overworld.
            c.area();
            c.area();
            BlockPos away = c.area().add(8, 0, 8);
            playerTick(master);
            master.setPosition(away.getX() + 0.5, 100, away.getZ() + 0.5);
            playerTick(master);
            serverTick();
            c.ok(near.getDistanceSq(master) < 1.0, "a 150-block jump takes the following maid along (" + near.getDistanceSq(master) + ")");
            c.ok(waiting.getDistanceSq(master) > 100.0, "a waiting maid stays");

            // To the Nether.
            WorldServer nether = DimensionManager.getWorld(-1);
            if (nether == null) {
                DimensionManager.initDimension(-1);
                nether = DimensionManager.getWorld(-1);
            }
            c.ok(nether != null, "the Nether is there");
            if (nether == null) {
                return;
            }
            nether.getChunkProvider().provideChunk(0, 0);
            near.setPosition(master.posX + 2, 100, master.posZ);
            far.setPosition(master.posX + 25, 100, master.posZ);
            playerTick(master);
            master.dimension = -1;
            master.setPosition(8.5, 70, 8.5);
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(master, 0, -1));
            serverTick();
            Entity moved = null;
            for (Entity e : nether.loadedEntityList) {
                if (e.getUniqueID().equals(near.getUniqueID()) && !e.isDead) {
                    moved = e;
                }
            }
            Kit.log("follow nether: near dead {} dim {} at {}, far dead {} at {}, nether entities {}", near.isDead, near.dimension,
                    near.getPosition(), far.isDead, far.getPosition(), nether.loadedEntityList.size());
            c.ok(near.isDead, "the maid left the overworld");
            c.ok(moved instanceof EntityLittleMaid, "and is in the Nether");
            c.ok(!far.isDead, "a maid 25 blocks away stays behind");
            if (moved instanceof EntityLittleMaid) {
                EntityLittleMaid there = (EntityLittleMaid) moved;
                c.ok(there.getDistanceSq(8.5, 70, 8.5) < 1.0, "she is beside her master (" + there.getPosition() + ")");
                // (Her master is in the Nether only on paper here, so ask by UUID.)
                c.ok(there.isContract() && master.getUniqueID().equals(there.getOwnerId()), "still contracted to them");
                c.eq("Fencer", there.getMaidModeString(), "still a fencer");
                c.eq(5, Kit.count(there, Items.DIAMOND), "with her inventory");
                there.setDead();
            }
            master.dimension = 0;
            waiting.setDead();
            far.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }
}
