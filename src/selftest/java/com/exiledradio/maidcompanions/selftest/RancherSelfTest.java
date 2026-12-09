package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.jobs.RancherMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * The Rancher job: a lead makes her a rancher; she walks to two cows and feeds them wheat from her inventory so they
 * breed; she stops at the cap of grown animals; she never feeds tamed pets; she grows a calf; the porter leaves her
 * feed alone; with no feed she does nothing.
 */
final class RancherSelfTest implements SelfTest {

    @Override
    public String name() {
        return "rancher";
    }

    private static EntityCow cow(Check c, BlockPos at, boolean child) {
        EntityCow cow = new EntityCow(c.world);
        cow.setPosition(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        if (child) {
            cow.setGrowingAge(-24000);
        }
        c.world.spawnEntity(cow);
        return cow;
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "rancher", area.add(10, 0, 10));
        int cap = ModConfig.rancher.cap;
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.LEAD), 40);
            c.eq(RancherMode.MODE, maid.getMaidModeString(), "a lead makes her a rancher");

            List<EntityAnimal> none = RancherMode.plan(maid);
            EntityCow a = cow(c, area.add(13, 0, 12), false);
            EntityCow b = cow(c, area.add(14, 0, 13), false);
            c.ok(RancherMode.plan(maid).isEmpty(), "with no wheat she has nothing to do (" + none.size() + ")");

            maid.maidInventory.setInventorySlotContents(0, new ItemStack(Items.WHEAT, 10));
            maid.maidInventory.markDirty();
            c.eq(2, RancherMode.plan(maid).size(), "with wheat she plans to feed both cows");
            c.ok(maid.jobController.isCancelPutChestItemStack(new ItemStack(Items.WHEAT), 0), "the porter leaves her wheat");

            for (int t = 0; t < 400 && !(a.isInLove() && b.isInLove()); t++) {
                maid.onUpdate();
            }
            Kit.log("rancher: maid at {}, a love {} b love {}, wheat {}", maid.getPosition(), a.isInLove(), b.isInLove(),
                    Kit.count(maid, Items.WHEAT));
            c.ok(a.isInLove() && b.isInLove(), "she walks to both cows and feeds them");
            c.eq(8, Kit.count(maid, Items.WHEAT), "two wheat used");
            c.ok(RancherMode.plan(maid).isEmpty(), "cows in love are not fed again");

            // The cap: two more grown cows, with the cap at 2.
            a.setDead();
            b.setDead();
            EntityCow d = cow(c, area.add(13, 0, 12), false);
            EntityCow e = cow(c, area.add(14, 0, 13), false);
            ModConfig.rancher.cap = 2;
            c.ok(RancherMode.plan(maid).isEmpty(), "at the cap of 2 grown cows she stops breeding");
            ModConfig.rancher.cap = 3;
            c.eq(2, RancherMode.plan(maid).size(), "under a cap of 3 she breeds them");
            ModConfig.rancher.cap = cap;
            d.setDead();
            e.setDead();

            // Tamed wolves are pets, never fed.
            maid.maidInventory.setInventorySlotContents(1, new ItemStack(Items.BEEF, 10));
            maid.maidInventory.markDirty();
            for (int i = 0; i < 2; i++) {
                EntityWolf wolf = new EntityWolf(c.world);
                wolf.setPosition(area.getX() + 12.5 + i, 100, area.getZ() + 12.5);
                wolf.setTamedBy(master);
                c.world.spawnEntity(wolf);
            }
            c.ok(RancherMode.plan(maid).isEmpty(), "tamed wolves are left alone");

            // A calf grows when fed.
            EntityCow calf = cow(c, area.add(9, 0, 9), true);
            int age = calf.getGrowingAge();
            List<EntityAnimal> young = RancherMode.plan(maid);
            c.ok(young.size() == 1 && young.get(0) == calf, "she plans to feed the calf");
            c.ok(RancherMode.feed(maid, calf), "she feeds it");
            c.ok(calf.getGrowingAge() > age, "and it grows (" + age + " -> " + calf.getGrowingAge() + ")");
            maid.setDead();
        } finally {
            ModConfig.rancher.cap = cap;
            Kit.remove(c, master);
        }
    }
}
