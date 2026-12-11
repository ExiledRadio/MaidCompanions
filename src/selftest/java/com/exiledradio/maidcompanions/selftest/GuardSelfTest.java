package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.lmr.combat.GuardStance;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

/**
 * The Guard stance: a Fencer with a shield in her offhand blocks a hit from the front (the shield wears) but not from
 * behind; goes for whoever hurts her master and whatever her master hits; drops a target far from her master; and a
 * maid in a job that doesn't fight doesn't guard.
 */
final class GuardSelfTest implements SelfTest {

    @Override
    public String name() {
        return "guard";
    }

    @Override
    public void run(Check c) throws Exception {
        BlockPos area = c.area();
        EntityPlayerMP master = Kit.master(c, "guard", area.add(8, 0, 6));
        try {
            EntityLittleMaid maid = Kit.maid(c, master, area.getX() + 8.5, area.getY(), area.getZ() + 8.5);
            Kit.hand(maid, new ItemStack(Items.IRON_SWORD), 40);
            maid.maidInventory.setInventorySlotContents(GuardStance.OFFHAND_SLOT, new ItemStack(Items.SHIELD));
            maid.maidInventory.markDirty();
            Kit.tick(maid, 5);
            c.eq("Fencer", maid.getMaidModeString(), "a sword makes her a Fencer");
            c.ok(GuardStance.guarding(maid), "a shield in her offhand: she stands guard");

            // She faces south (+z); a husk to the south is in front of her, one to the north behind.
            EntityHusk front = husk(c, area.getX() + 8.5, area.getZ() + 11.5);
            EntityHusk behind = husk(c, area.getX() + 8.5, area.getZ() + 5.5);
            face(maid, 0.0F);
            float health = maid.getHealth();
            boolean hurt = maid.attackEntityFrom(DamageSource.causeMobDamage(front), 5.0F);
            ItemStack shield = maid.maidInventory.getStackInSlot(GuardStance.OFFHAND_SLOT);
            c.ok(!hurt && maid.getHealth() == health, "a hit from the front lands on the shield");
            // 1 + the hit, after LittleMaidReengaged scales it by difficulty as for a player: 2 to 6.
            c.ok(shield.getItemDamage() >= 2 && shield.getItemDamage() <= 6, "the shield wears by the hit (" + shield.getItemDamage() + ")");
            maid.hurtResistantTime = 0;
            face(maid, 0.0F);
            maid.attackEntityFrom(DamageSource.causeMobDamage(behind), 2.0F);
            c.ok(maid.getHealth() < health, "a hit from behind gets through");

            // Whoever hurts her master.
            maid.setAttackTarget(null);
            MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(master, DamageSource.causeMobDamage(front), 1.0F));
            c.eq(front, maid.getAttackTarget(), "she goes for whoever hurts her master");
            // Whatever her master hits.
            maid.setAttackTarget(null);
            MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(master, behind));
            c.eq(behind, maid.getAttackTarget(), "she goes for what her master hits");

            // The leash: a target far from her master is dropped.
            EntityHusk far = husk(c, area.getX() + 30.5, area.getZ() + 28.5);
            maid.setAttackTarget(far);
            Kit.tick(maid, 10);
            c.ok(maid.getAttackTarget() != far, "a target far from her master is dropped");

            // A job that doesn't fight: no guarding.
            Kit.hand(maid, new ItemStack(Blocks.CHEST), 40);
            c.ok(!GuardStance.guarding(maid), "a Sorter with a shield doesn't stand guard (" + maid.getMaidModeString() + ")");

            front.setDead();
            behind.setDead();
            far.setDead();
            maid.setDead();
        } finally {
            Kit.remove(c, master);
        }
    }

    private static EntityHusk husk(Check c, double x, double z) {
        EntityHusk h = new EntityHusk(c.world);
        h.setPosition(x, 100, z);
        h.setNoAI(true);
        c.world.spawnEntity(h);
        return h;
    }

    private static void face(EntityLittleMaid maid, float yaw) {
        maid.rotationYaw = yaw;
        maid.rotationYawHead = yaw;
        maid.renderYawOffset = yaw;
        maid.rotationPitch = 0.0F;
    }
}
