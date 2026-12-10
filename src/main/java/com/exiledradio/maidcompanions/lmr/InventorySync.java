package com.exiledradio.maidcompanions.lmr;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.network.LMRMessage;
import net.blacklab.lmr.network.LMRNetwork;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * LittleMaidReengaged sends a maid's inventory to players only when it changes, so a player who comes into range (or
 * logs in) sees her hands empty until then: no crossbow, no brush. This sends it to each player as they start seeing
 * her; Forge fires the event after her spawn packet.
 */
public final class InventorySync {

    @SubscribeEvent
    public void startTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof EntityLittleMaid) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getEntityPlayer() instanceof FakePlayer) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        if (player.connection == null || player.connection.getNetworkManager().channel() == null) {
            return;
        }
        EntityLittleMaid maid = (EntityLittleMaid) event.getTarget();
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setTag("Inventory", maid.maidInventory.writeToNBT(new NBTTagList()));
        LMRNetwork.sendPacketToPlayer(LMRMessage.EnumPacketMode.SERVER_LITTLE_MAID_INVENTORY, maid.getEntityId(), nbt, player);
    }
}
