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

    /**
     * Tricky Trials' dyed bundles count too, and a bundle in her hand keeps what it holds: she collects into her own
     * inventory, the porter and the quartermaster leave her hand alone, and the bundle comes back out whole.
     */
    private void bundles(Check c, EntityPlayerMP master, BlockPos area) {
        Item red = Registries.item("trickytrialsbackport:red_bundle");
        if (red == null) {
            c.ok(true, "Tricky Trials not installed: bundle checks skipped");
            return;
        }
        for (String id : new String[] {"trickytrialsbackport:red_bundle", "trickytrialsbackport:light_blue_bundle", "trickytrialsbackport:black_bundle"}) {
            EntityLittleMaid m = Kit.maid(c, master, area.getX() + 6.5, 100, area.getZ() + 4.5);
            Kit.hand(m, new ItemStack(Registries.item(id)), 40);
            c.eq(CollectorMode.MODE, m.getMaidModeString(), id + " makes her a collector");
            m.setDead();
        }

        ItemStack bundle = new ItemStack(red);
        net.minecraft.nbt.NBTTagList list = new net.minecraft.nbt.NBTTagList();
        list.appendTag(new ItemStack(Items.SUGAR, 16).writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        list.appendTag(new ItemStack(Items.DIAMOND, 3).writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        tag.setTag("BundleContents", list);
        bundle.setTagCompound(tag);
        net.minecraft.nbt.NBTTagCompound before = tag.copy();

        master.setPosition(area.getX() + 4.5, 100, area.getZ() + 4.5);
        EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 8.5);
        Kit.hand(maid, bundle, 40);
        c.eq(CollectorMode.MODE, maid.getMaidModeString(), "a red bundle holding sugar and diamonds makes her a collector");
        EntityItem drop = new EntityItem(c.world, area.getX() + 11.5, 100.2, area.getZ() + 10.5, new ItemStack(Items.SUGAR, 5));
        drop.setDefaultPickupDelay();
        c.world.spawnEntity(drop);
        for (int t = 0; t < 400 && !drop.isDead; t++) {
            maid.onUpdate();
            drop.onUpdate();
        }
        Kit.log("collector bundle: maid at {} mode {}, drop at {} dead {}, sugar {}", maid.getPosition(), maid.getMaidModeString(),
                drop.getPosition(), drop.isDead, Kit.count(maid, Items.SUGAR));
        c.ok(drop.isDead, "she picks up the sugar on the ground");
        int hand = net.blacklab.lmr.inventory.InventoryLittleMaid.handInventoryOffset;
        ItemStack held = maid.maidInventory.getStackInSlot(hand);
        c.ok(held.getItem() == red && before.equals(held.getTagCompound()),
                "it goes to her inventory, not the bundle; the bundle still holds 16 sugar and 3 diamonds (" + held.getTagCompound() + ")");

        // A full collector on her own: the porter empties her inventory, never her hand.
        BlockPos box = area.add(14, 0, 14);
        c.world.setBlockState(box, Blocks.PURPLE_SHULKER_BOX.getDefaultState());
        com.exiledradio.maidcompanions.lmr.jobs.StorageDepositAI.deposit(maid, box);
        held = maid.maidInventory.getStackInSlot(hand);
        c.ok(held.getItem() == red && before.equals(held.getTagCompound()), "the porter leaves the bundle and its contents in her hand");
        c.world.setBlockToAir(box);

        // Taking it back, as her inventory screen does: the hand slot's stack, whole.
        // (LittleMaidReengaged's own removeStackFromSlot throws for her hand slots; the screen's slot reads and clears it.)
        ItemStack taken = maid.maidInventory.getStackInSlot(hand);
        maid.maidInventory.setInventorySlotContents(hand, ItemStack.EMPTY);
        maid.maidInventory.markDirty();
        c.ok(taken.getItem() == red && before.equals(taken.getTagCompound()), "taken out of her hand, the bundle still holds everything");
        maid.setDead();
    }

    /**
     * On snowy ground: LittleMaidReengaged's own collecting looks from her feet, so the snow layer she stands in hides
     * every drop from it. Her own fetching still takes her to the drop.
     */
    private void snow(Check c, EntityPlayerMP master, BlockPos area) {
        master.setPosition(area.getX() + 7.5, 100, area.getZ() + 18.5);
        c.fill(area.add(4, 0, 16), area.add(20, 0, 30), Blocks.SNOW_LAYER.getDefaultState());
        EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, 100, area.getZ() + 20.5);
        Kit.hand(maid, new ItemStack(Blocks.HOPPER), 40);
        EntityItem drop = new EntityItem(c.world, area.getX() + 14.5, 100.3, area.getZ() + 25.5, new ItemStack(Items.FLINT, 4));
        drop.setDefaultPickupDelay();
        c.world.spawnEntity(drop);
        for (int t = 0; t < 20; t++) {
            drop.onUpdate();
        }
        c.ok(c.world.getBlockState(maid.getPosition()).getBlock() == Blocks.SNOW_LAYER && !maid.aiCollectItem.canEntityItemBeSeen(drop),
                "standing in snow, LittleMaidReengaged's own collecting can't see the drop");
        for (int t = 0; t < 400 && Kit.count(maid, Items.FLINT) == 0; t++) {
            maid.onUpdate();
            drop.onUpdate();
        }
        Kit.log("collector snow: maid at {}, drop at {} dead {} ground {}", maid.getPosition(), drop.getPosition(), drop.isDead, drop.onGround);
        c.eq(4, Kit.count(maid, Items.FLINT), "on snow she still walks to the flint and takes it");
        maid.setDead();
        c.fill(area.add(4, 0, 16), area.add(20, 0, 30), Blocks.AIR.getDefaultState());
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
            snow(c, master, area);
            bundles(c, master, area);
            c.ok(Items.DIAMOND != null, "done");
        } finally {
            Kit.remove(c, master);
        }
    }
}
