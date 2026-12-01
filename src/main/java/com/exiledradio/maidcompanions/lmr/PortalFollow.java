package com.exiledradio.maidcompanions.lmr;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.ModConfig;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Maids following a player go where the player goes: through a Nether or End portal, or any other change of dimension
 * (a command, a mod's teleporter), and across a long jump within one dimension (a waystone, /home), which would
 * otherwise leave them in chunks that unload behind the player.
 *
 * <p>Each player's position is remembered at the end of their tick. When they change dimension or jump, the maids
 * following them near that last position are moved at the end of the server tick, never while the player's own move
 * is under way: another dimension through {@link Entity#changeDimension(int, ITeleporter)} (vanilla's copy by NBT,
 * so her inventory, contract and job come along), the same dimension by setting her position.
 */
public final class PortalFollow {

    /** A move within one dimension farther than this, in one tick, takes the maids along. */
    static final double JUMP = 48.0;

    private final Map<UUID, double[]> last = new HashMap<UUID, double[]>();
    private final List<Move> pending = new ArrayList<Move>();

    /** Maids to move to a player. */
    static final class Move {
        final EntityPlayerMP player;
        final List<EntityLittleMaid> maids;

        Move(EntityPlayerMP player, List<EntityLittleMaid> maids) {
            this.player = player;
            this.maids = maids;
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayer player = event.player;
        double[] was = last.get(player.getUniqueID());
        if (was != null && ModConfig.follow.enabled && (int) was[3] == player.dimension && !player.isRiding()) {
            double dx = player.posX - was[0], dy = player.posY - was[1], dz = player.posZ - was[2];
            if (dx * dx + dy * dy + dz * dz > JUMP * JUMP) {
                queue((EntityPlayerMP) player, player.world, was);
            }
        }
        if (was == null) {
            was = new double[4];
            last.put(player.getUniqueID(), was);
        }
        was[0] = player.posX;
        was[1] = player.posY;
        was[2] = player.posZ;
        was[3] = player.dimension;
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!ModConfig.follow.enabled || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        if (!ModConfig.follow.end && (event.fromDim == 1 || event.toDim == 1)) {
            return;
        }
        double[] was = last.get(event.player.getUniqueID());
        WorldServer from = DimensionManager.getWorld(event.fromDim);
        if (was == null || from == null || (int) was[3] != event.fromDim) {
            return;
        }
        queue((EntityPlayerMP) event.player, from, was);
        // The player's new position is the one to measure the next jump from.
        was[0] = event.player.posX;
        was[1] = event.player.posY;
        was[2] = event.player.posZ;
        was[3] = event.toDim;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        last.remove(event.player.getUniqueID());
    }

    private void queue(EntityPlayerMP player, World world, double[] at) {
        double r = ModConfig.follow.range;
        List<EntityLittleMaid> maids = world.getEntitiesWithinAABB(EntityLittleMaid.class,
                new AxisAlignedBB(at[0] - r, at[1] - r, at[2] - r, at[0] + r, at[1] + r, at[2] + r));
        maids.removeIf(m -> !Maids.following(m, player) || m.getDistanceSq(at[0], at[1], at[2]) > r * r || m.isRiding());
        if (!maids.isEmpty()) {
            pending.add(new Move(player, maids));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending.isEmpty()) {
            return;
        }
        List<Move> moves = new ArrayList<Move>(pending);
        pending.clear();
        for (Move move : moves) {
            EntityPlayerMP player = move.player;
            if (player.isDead || player.hasDisconnected()) {
                continue;
            }
            for (Iterator<EntityLittleMaid> it = move.maids.iterator(); it.hasNext(); ) {
                EntityLittleMaid maid = it.next();
                if (maid.isDead) {
                    continue;
                }
                try {
                    if (maid.dimension == player.dimension) {
                        maid.dismountRidingEntity();
                        maid.getNavigator().clearPath();
                        maid.setLocationAndAngles(player.posX, player.posY, player.posZ, player.rotationYaw, 0.0F);
                        maid.setPositionAndUpdate(player.posX, player.posY, player.posZ);
                        maid.fallDistance = 0.0F;
                    } else {
                        Entity moved = maid.changeDimension(player.dimension, new ToPlayer(player));
                        if (moved == null) {
                            MaidCompanions.LOGGER.debug("A maid could not follow {} to dimension {}", player.getName(), player.dimension);
                        }
                    }
                } catch (RuntimeException e) {
                    MaidCompanions.LOGGER.warn("A maid could not follow {}", player.getName(), e);
                }
            }
        }
    }

    /** Places a maid on the player, wherever their portal or teleport put them. */
    static final class ToPlayer implements ITeleporter {
        private final EntityPlayer player;

        ToPlayer(EntityPlayer player) {
            this.player = player;
        }

        @Override
        public void placeEntity(World world, Entity entity, float yaw) {
            entity.setLocationAndAngles(player.posX, player.posY, player.posZ, player.rotationYaw, 0.0F);
            entity.motionX = entity.motionY = entity.motionZ = 0.0;
            entity.fallDistance = 0.0F;
        }

        @Override
        public boolean isVanilla() {
            return false;
        }
    }
}
