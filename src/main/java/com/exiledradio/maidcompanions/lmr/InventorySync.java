package com.exiledradio.maidcompanions.lmr;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.network.LMRMessage;
import net.blacklab.lmr.network.LMRNetwork;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.item.Item;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * LittleMaidReengaged sends a maid's inventory to players only when it changes, so a player who comes into range (or
 * logs in) sees her hands empty until then: no crossbow, no brush. This sends it to each player as they start seeing
 * her; Forge fires the event after her spawn packet.
 *
 * <p>That alone misses a maid whose hands are filled in the tick she spawns (the tracker sees her inside
 * {@code spawnEntity}, before the hand is set), so it also watches what each maid holds: when her main or off hand
 * changes, or a player has just started seeing her, everyone around gets her inventory again.
 */
public final class InventorySync {

    static final int CHECK_EVERY = 5;
    /** What each maid held in her main and off hand when last sent. */
    private final Map<EntityLittleMaid, Item[]> sent = new WeakHashMap<EntityLittleMaid, Item[]>();

    @SubscribeEvent
    public void onUpdate(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLittleMaid) || event.getEntityLiving().world.isRemote
                || event.getEntityLiving().ticksExisted % CHECK_EVERY != 0) {
            return;
        }
        EntityLittleMaid maid = (EntityLittleMaid) event.getEntityLiving();
        Item[] now = {maid.getHeldItemMainhand().getItem(), maid.getHeldItemOffhand().getItem()};
        Item[] last = sent.get(maid);
        if (last == null || last[0] != now[0] || last[1] != now[1]) {
            sent.put(maid, now);
            LMRNetwork.syncLittleMaidInventory(maid);
        }
    }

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
        // Once more a moment later, to everyone: what she holds may be set later in the tick she spawned.
        sent.remove(maid);
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setTag("Inventory", maid.maidInventory.writeToNBT(new NBTTagList()));
        LMRNetwork.sendPacketToPlayer(LMRMessage.EnumPacketMode.SERVER_LITTLE_MAID_INVENTORY, maid.getEntityId(), nbt, player);
    }
}
