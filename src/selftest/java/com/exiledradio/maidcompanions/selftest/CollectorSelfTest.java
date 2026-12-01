package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.lmr.jobs.CollectorMode;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * The Collector job: a hopper (and Tricky Trials' bundle, when there) in her hand makes her a collector; she walks to
 * a drop and takes it, even one a fencer would leave; experience she reaches goes to her master.
 */
final class CollectorSelfTest implements SelfTest {

    @Override
    public String name() {
        return "collector";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "collector", area.add(4, 0, 4));
        try {
            Item bundle = Registries.item("trickytrialsbackport:bundle");
            if (bundle != null) {
                EntityLittleMaid b = Kit.maid(c, master, area.getX() + 6.5, 100, area.getZ() + 4.5);
                Kit.hand(b, new ItemStack(bundle), 40);
                c.eq(CollectorMode.MODE, b.getMaidModeString(), "a bundle makes her a collector");
                b.setDead();
            }
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Blocks.HOPPER), 40);
            c.eq(CollectorMode.MODE, maid.getMaidModeString(), "a hopper makes her a collector");

            EntityItem drop = new EntityItem(c.world, area.getX() + 13.5, 100.2, area.getZ() + 12.5, new ItemStack(Blocks.COBBLESTONE, 7));
            drop.setDefaultPickupDelay();
            c.world.spawnEntity(drop);
            for (int t = 0; t < 400 && Kit.count(maid, Item.getItemFromBlock(Blocks.COBBLESTONE)) == 0; t++) {
                maid.onUpdate();
                drop.onUpdate();
            }
            Kit.log("collector maid at {}, drop at {} dead {} ground {}", maid.getPosition(), drop.getPosition(), drop.isDead, drop.onGround);
            c.eq(7, Kit.count(maid, Item.getItemFromBlock(Blocks.COBBLESTONE)), "she walks to the cobblestone and takes it");

            int before = master.experienceTotal;
            EntityXPOrb orb = new EntityXPOrb(c.world, maid.posX, maid.posY + 0.2, maid.posZ, 7);
            orb.delayBeforeCanPickup = 0;
            c.world.spawnEntity(orb);
            master.setPosition(area.getX() + 30.5, 100, area.getZ() + 30.5);
            int taken = CollectorMode.collectExperience(maid);
            c.eq(7, taken, "she takes the orb she stands on");
            c.ok(orb.isDead, "and it is gone");
            c.eq(before + 7, master.experienceTotal, "its 7 experience go to her master");

            // An orb that reaches her body (LittleMaidReengaged gives it to her fake player) also goes to her master.
            int before2 = master.experienceTotal;
            EntityXPOrb touching = new EntityXPOrb(c.world, maid.posX, maid.posY, maid.posZ, 5);
            touching.delayBeforeCanPickup = 0;
            c.world.spawnEntity(touching);
            maid.maidAvatar.xpCooldown = 0;
            touching.onCollideWithPlayer(maid.maidAvatar);
            c.ok(touching.isDead, "an orb touching her is taken");
            c.eq(before2 + 5, master.experienceTotal, "and its experience goes to her master, not her fake player");
            maid.setDead();
            c.ok(Items.DIAMOND != null, "done");
        } finally {
            Kit.remove(c, master);
        }
    }
}
