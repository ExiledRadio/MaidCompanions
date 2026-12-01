package com.exiledradio.maidcompanions.lmr;

import com.exiledradio.maidcompanions.ModConfig;

import firis.lmlib.api.constant.EnumSound;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemLingeringPotion;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSplashPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Any maid following a player looks after them, from what she carries:
 *
 * <ul>
 *   <li><b>Potion</b>: at {@code medic.health} percent or less, a potion of Healing or Regeneration. A drinkable one
 *       works on the player at once and leaves her the glass bottle; a splash or lingering one she throws on them.</li>
 *   <li><b>Food</b>: at {@code medic.hunger} or less, the food that fills them up best without waste.</li>
 *   <li><b>Milk</b>: a milk bucket when an effect harms them (Poison, Wither, Weakness...); never for an omen, which
 *       milk would take away.</li>
 * </ul>
 *
 * <p>A healer maid already feeds and heals her master (LittleMaidReengaged's own job), so this leaves food and potions to
 * her and only adds milk. One thing per maid every two seconds.
 */
public final class FieldMedic {

    static final int PERIOD = 40;

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote || !ModConfig.medic.enabled
                || player.ticksExisted % PERIOD != 23 || player.isSpectator() || player.capabilities.isCreativeMode || player.isDead) {
            return;
        }
        for (EntityLittleMaid maid : Maids.followingNear(player, ModConfig.medic.range)) {
            if (tend(maid, player) != null) {
                break;
            }
        }
    }

    /** What she did for the player, or null for nothing. */
    public static String tend(EntityLittleMaid maid, EntityPlayer player) {
        boolean healer = "Healer".equals(maid.getMaidModeString());
        if (!healer && player.getHealth() <= player.getMaxHealth() * ModConfig.medic.health / 100.0F && potion(maid, player)) {
            return "potion";
        }
        if (ModConfig.medic.milk && harmed(player) && milk(maid, player)) {
            return "milk";
        }
        if (!healer && player.getFoodStats().getFoodLevel() <= ModConfig.medic.hunger && feed(maid, player)) {
            return "food";
        }
        return null;
    }

    static boolean potion(EntityLittleMaid maid, EntityPlayer player) {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack stack = maid.maidInventory.getStackInSlot(i);
            if (!(stack.getItem() instanceof ItemPotion) || !heals(stack)) {
                continue;
            }
            ItemStack one = stack.splitStack(1);
            if (stack.isEmpty()) {
                maid.maidInventory.setInventorySlotContents(i, ItemStack.EMPTY);
            }
            if (one.getItem() instanceof ItemSplashPotion || one.getItem() instanceof ItemLingeringPotion) {
                EntityPotion thrown = new EntityPotion(maid.world, maid, one);
                thrown.setPosition(player.posX, player.posY + player.height + 0.3, player.posZ);
                thrown.motionX = thrown.motionZ = 0.0;
                thrown.motionY = -0.3;
                maid.world.spawnEntity(thrown);
            } else {
                for (PotionEffect effect : PotionUtils.getEffectsFromStack(one)) {
                    if (effect.getPotion().isInstant()) {
                        effect.getPotion().affectEntity(maid, maid, player, effect.getAmplifier(), 1.0D);
                    } else {
                        player.addPotionEffect(new PotionEffect(effect));
                    }
                }
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!maid.maidInventory.addItemStackToInventory(bottle)) {
                    maid.entityDropItem(bottle, 0.5F);
                }
            }
            maid.maidInventory.markDirty();
            maid.setSwing(10, EnumSound.HEALING_POTION, true);
            return true;
        }
        return false;
    }

    static boolean heals(ItemStack stack) {
        for (PotionEffect effect : PotionUtils.getEffectsFromStack(stack)) {
            if (effect.getPotion() == MobEffects.INSTANT_HEALTH || effect.getPotion() == MobEffects.REGENERATION) {
                return true;
            }
        }
        return false;
    }

    /** An effect that harms them and that milk should take away; never while an omen is on them. */
    static boolean harmed(EntityPlayer player) {
        boolean bad = false;
        for (PotionEffect effect : player.getActivePotionEffects()) {
            Potion potion = effect.getPotion();
            String id = String.valueOf(potion.getRegistryName());
            if (id.contains("omen")) {
                return false;
            }
            bad |= potion.isBadEffect() && effect.getDuration() > 60 && effect.isCurativeItem(new ItemStack(Items.MILK_BUCKET));
        }
        return bad;
    }

    static boolean milk(EntityLittleMaid maid, EntityPlayer player) {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack stack = maid.maidInventory.getStackInSlot(i);
            if (stack.getItem() != Items.MILK_BUCKET) {
                continue;
            }
            player.curePotionEffects(stack);
            maid.maidInventory.setInventorySlotContents(i, stack.getCount() > 1 ? shrunk(stack) : new ItemStack(Items.BUCKET));
            if (stack.getCount() > 1 && !maid.maidInventory.addItemStackToInventory(new ItemStack(Items.BUCKET))) {
                maid.entityDropItem(new ItemStack(Items.BUCKET), 0.5F);
            }
            maid.maidInventory.markDirty();
            maid.setSwing(10, EnumSound.HEALING, true);
            return true;
        }
        return false;
    }

    private static ItemStack shrunk(ItemStack stack) {
        stack.shrink(1);
        return stack;
    }

    static boolean feed(EntityLittleMaid maid, EntityPlayer player) {
        if (!player.canEat(false)) {
            return false;
        }
        int room = 20 - player.getFoodStats().getFoodLevel();
        int best = -1, bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack stack = maid.maidInventory.getStackInSlot(i);
            if (!(stack.getItem() instanceof ItemFood) || Maids.isContractFood(stack) || bad(stack)) {
                continue;
            }
            int heal = ((ItemFood) stack.getItem()).getHealAmount(stack);
            // Fills the most without going over; past full, the less wasted the better.
            int score = heal <= room ? heal * 2 : room * 2 - (heal - room);
            if (score > bestScore) {
                best = i;
                bestScore = score;
            }
        }
        if (best < 0) {
            return false;
        }
        ItemStack stack = maid.maidInventory.getStackInSlot(best);
        ItemStack left = stack.getItem().onItemUseFinish(stack, maid.world, player);
        maid.maidInventory.setInventorySlotContents(best, left.isEmpty() ? ItemStack.EMPTY : left);
        maid.maidInventory.markDirty();
        maid.setSwing(10, EnumSound.HEALING, true);
        maid.addMaidExperience(2.4F);
        return true;
    }

    /** Food that harms: rotten flesh, spider eyes, raw chicken, pufferfish, poisonous potatoes. */
    static boolean bad(ItemStack stack) {
        return stack.getItem() == Items.ROTTEN_FLESH || stack.getItem() == Items.SPIDER_EYE || stack.getItem() == Items.CHICKEN
                || stack.getItem() == Items.POISONOUS_POTATO || stack.getItem() == Items.FISH && stack.getMetadata() == 3;
    }
}
