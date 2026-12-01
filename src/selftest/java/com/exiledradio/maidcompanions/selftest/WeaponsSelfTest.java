package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;

/**
 * The weapons moved from Tricky Trials and Village & Pillage: a mace makes a fencer, about a quarter of her hits smash
 * (6 + 12 from 3 blocks), a real fall always smashes, her friends stay out of the knockback; a crossbow makes an
 * archer. Each part is skipped when its mod is not installed.
 */
final class WeaponsSelfTest implements SelfTest {

    @Override
    public String name() {
        return "weapons";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "weapons", area.add(8, 0, 8));
        try {
            EntityLittleMaid control = Kit.maid(c, master, area.getX() + 4.5, 100, area.getZ() + 6.5);
            Kit.hand(control, new ItemStack(Items.DIAMOND_SWORD), 40);
            c.eq("Fencer", control.getMaidModeString(), "control: a diamond sword makes her a fencer");
            control.setDead();
            mace(c, master, area);
            crossbow(c, master, area);
        } finally {
            Kit.remove(c, master);
        }
    }

    private void crossbow(Check c, EntityPlayerMP master, BlockPos area) {
        Item crossbow = Registries.item("villagerbackport:crossbow");
        if (crossbow == null) {
            c.ok(true, "Village & Pillage Backport not installed: crossbow skipped");
            return;
        }
        EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 10.5, 100, area.getZ() + 4.5);
        Kit.hand(maid, new ItemStack(crossbow), 40);
        c.eq("Archer", maid.getMaidModeString(), "a crossbow in her hand slot makes her an archer");
        c.ok(maid.getHeldItemMainhand().getItem() == crossbow, "she holds the crossbow");
        maid.setDead();
    }

    private void mace(Check c, EntityPlayerMP master, BlockPos area) throws Exception {
        Item mace = Registries.item("trickytrialsbackport:mace");
        if (mace == null) {
            c.ok(true, "Tricky Trials Backport not installed: mace skipped");
            return;
        }
        if (!com.exiledradio.maidcompanions.lmr.combat.MaidMace.active()) {
            c.ok(true, "Tricky Trials still handles maid maces itself: our mace stands down (smash rate checked once)");
        }
        int chance = ModConfig.mace.smashChance;
        double height = ModConfig.mace.smashHeight;
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 6.5, 100, area.getZ() + 6.5);
            Kit.hand(maid, new ItemStack(mace), 40);
            c.eq("Fencer", maid.getMaidModeString(), "a mace in her hand slot makes her a fencer");
            c.ok(maid.getHeldItemMainhand().getItem() == mace, "she holds the mace");
            ModConfig.mace.smashChance = 25;
            ModConfig.mace.smashHeight = 3.0;
            hits(c, maid, master, area);
            maid.setDead();
        } finally {
            ModConfig.mace.smashChance = chance;
            ModConfig.mace.smashHeight = height;
        }
    }

    private static EntityZombie dummy(Check c, double x, double z) {
        EntityZombie zombie = new EntityZombie(c.world);
        zombie.setPosition(x, 100, z);
        zombie.setNoAI(true);
        zombie.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1000.0);
        zombie.setHealth(1000.0F);
        zombie.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(0.0);
        c.world.spawnEntity(zombie);
        zombie.onGround = true;
        return zombie;
    }

    /** One full-strength hit; @return the damage it dealt */
    private static float hit(EntityLittleMaid maid, EntityZombie zombie) throws Exception {
        Field swing = ReflectionHelper.findField(net.minecraft.entity.EntityLivingBase.class, "ticksSinceLastSwing", "field_184617_aD");
        swing.setInt(maid.maidAvatar, 1000);
        zombie.hurtResistantTime = 0;
        zombie.setHealth(1000.0F);
        zombie.motionX = zombie.motionY = zombie.motionZ = 0.0;
        float before = zombie.getHealth();
        maid.attackEntityAsMob(zombie);
        return before - zombie.getHealth();
    }

    private void hits(Check c, EntityLittleMaid maid, EntityPlayerMP master, BlockPos area) throws Exception {
        double x = area.getX() + 16.5, z = area.getZ() + 16.5;
        EntityZombie target = dummy(c, x, z);
        EntityZombie bystander = dummy(c, x + 1.5, z);
        EntityLittleMaid other = Kit.maid(c, master, x, 100, z + 1.5);
        master.setPosition(x - 1.5, 100, z);
        maid.setPosition(x, 100, z - 1.2);
        maid.fallDistance = 0.0F;
        maid.onGround = true;

        int smashes = 0, normal = 0, odd = 0;
        boolean friendsStill = true, bystanderPushed = false, fallGone = true;
        for (int i = 0; i < 400; i++) {
            master.motionX = master.motionY = master.motionZ = 0.0;
            other.motionX = other.motionY = other.motionZ = 0.0;
            bystander.motionX = bystander.motionY = bystander.motionZ = 0.0;
            float dealt = hit(maid, target);
            if (Math.abs(dealt - 6.0F) < 0.01F) {
                normal++;
            } else if (Math.abs(dealt - 18.0F) < 0.01F) {
                smashes++;
                bystanderPushed |= bystander.motionY > 0.5;
                friendsStill &= master.motionY == 0.0 && other.motionY == 0.0;
            } else {
                odd++;
                Kit.log("weapons odd hit {}", dealt);
            }
            fallGone &= maid.fallDistance == 0.0F;
        }
        Kit.log("weapons 400 hits: {} smash (18), {} normal (6), {} other", smashes, normal, odd);
        c.ok(fallGone, "the made-up fall is gone after every hit");
        c.ok(smashes >= 70 && smashes <= 130, "about a quarter of her hits smash at 25% (" + smashes + " of 400)");
        c.eq(0, odd, "every hit is 6 or 18 (6 + 3 blocks' 12)");
        c.ok(bystanderPushed, "a smash knocks back the zombie beside the target");
        c.ok(friendsStill, "and never her master or the other maid");

        int was = ModConfig.mace.smashChance;
        ModConfig.mace.smashChance = 0;
        int zero = 0;
        for (int i = 0; i < 50; i++) {
            zero += hit(maid, target) > 6.01F ? 1 : 0;
        }
        ModConfig.mace.smashChance = was;
        boolean ours = com.exiledradio.maidcompanions.lmr.combat.MaidMace.active();
        if (ours) {
            c.eq(0, zero, "at 0% she never smashes");
        }

        maid.fallDistance = 5.0F;
        float fell = hit(maid, target);
        c.ok(Math.abs(fell - 22.0F) < 0.01F, "a real 5-block fall smashes for 6 + 16 (" + fell + ")");
        c.ok(maid.fallDistance == 0.0F, "and ends her fall");

        if (ours) {
            ModConfig.mace.smashHeight = 8.0;
            ModConfig.mace.smashChance = 100;
            float eight = hit(maid, target);
            c.ok(Math.abs(eight - 28.0F) < 0.01F, "100% from 8 blocks: 6 + 22 (" + eight + ")");
        }
        target.setDead();
        bystander.setDead();
        other.setDead();
    }
}
