package com.exiledradio.maidcompanions.lmr;

import net.blacklab.lmr.config.LMRConfig;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import java.util.List;

/** Questions about a FirisPatch maid that every helper asks. */
public final class Maids {

    private Maids() {
    }

    /** Contracted to {@code player}, alive, and neither waiting nor working on her own: she is following them. */
    public static boolean following(EntityLittleMaid maid, EntityPlayer player) {
        return maid.isEntityAlive() && maid.isContractEX() && !maid.isMaidWait() && !maid.isFreedom()
                && maid.isMaidContractOwner(player);
    }

    /** Maids following {@code player} within {@code range} blocks. */
    public static List<EntityLittleMaid> followingNear(EntityPlayer player, double range) {
        List<EntityLittleMaid> maids = player.world.getEntitiesWithinAABB(EntityLittleMaid.class,
                player.getEntityBoundingBox().grow(range));
        maids.removeIf(m -> !following(m, player) || m.getDistanceSq(player) > range * range);
        return maids;
    }

    /** Her main inventory slots, the 18 a player sees; her hands and armor come after them and are never given away. */
    public static int mainSlots() {
        return InventoryLittleMaid.maxInventorySize;
    }

    /** Sugar and cake keep her contract going: helpers never give them away or store them. */
    public static boolean isContractFood(ItemStack stack) {
        return LMRConfig.isCfgSugarItemStack(stack) || LMRConfig.isCfgCakeItemStack(stack);
    }

    /**
     * Her arm swing, as players see it. LittleMaidReengaged replays a maid's own swing state on the client each tick, so
     * the vanilla {@code swingArm} never shows there; its own swing does, and is sent to players. Her attack cooldown is
     * kept as it is.
     */
    public static void swing(EntityLittleMaid maid) {
        maid.setSwing(maid.getSwingStatusDominant().attackTime, firis.lmlib.api.constant.EnumSound.NULL, true);
    }
}
