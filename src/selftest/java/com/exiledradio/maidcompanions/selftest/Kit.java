package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/** Real maids and masters for the tests. */
final class Kit {

    private Kit() {
    }

    static EntityPlayerMP master(Check c, String name, BlockPos at) {
        EntityPlayerMP master = Players.real(c.world, name);
        master.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        master.inventory.clear();
        c.world.spawnEntity(master);
        return master;
    }

    static void remove(Check c, EntityPlayer master) {
        c.world.removeEntityDangerously(master);
    }

    /** A maid contracted to {@code master} (what cake does), following them. */
    static EntityLittleMaid maid(Check c, EntityPlayer master, double x, double y, double z) {
        EntityLittleMaid maid = new EntityLittleMaid(c.world);
        maid.setPosition(x, y, z);
        c.world.spawnEntity(maid);
        maid.setFirstContract(master);
        maid.setMaidWait(false);
        maid.setFreedom(false);
        // Her "contract remaining" flag is set on her first tick.
        tick(maid, 2);
        log("maid {}: dead {} contractEX {} contract {} remains {} wait {} freedom {} master {} owner {} following {} near {}",
                maid.getEntityId(), maid.isDead, maid.isContractEX(), maid.isContract(), maid.isRemainsContract(), maid.isMaidWait(),
                maid.isFreedom(), maid.getMaidMasterEntity(), maid.getOwnerId(),
                com.exiledradio.maidcompanions.lmr.Maids.following(maid, master),
                com.exiledradio.maidcompanions.lmr.Maids.followingNear(master, 64).size());
        return maid;
    }

    /** Into her hand slot, as her inventory screen does: the slot, then markDirty; then she ticks to take it up. */
    static void hand(EntityLittleMaid maid, ItemStack stack, int ticks) {
        maid.maidInventory.setInventorySlotContents(InventoryLittleMaid.handInventoryOffset, stack);
        maid.maidInventory.markDirty();
        tick(maid, ticks);
    }

    static void tick(EntityLittleMaid maid, int ticks) {
        for (int i = 0; i < ticks; i++) {
            maid.onUpdate();
        }
    }

    static int count(EntityLittleMaid maid, net.minecraft.item.Item item) {
        int n = 0;
        for (int i = 0; i < InventoryLittleMaid.maxInventorySize; i++) {
            ItemStack s = maid.maidInventory.getStackInSlot(i);
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    static void log(String fmt, Object... args) {
        MaidCompanions.LOGGER.info("SELFTEST " + fmt, args);
    }
}
