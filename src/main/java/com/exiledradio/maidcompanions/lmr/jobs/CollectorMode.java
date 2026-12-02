package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTrigger;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTriggerRegisterHelper;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Collector job: a bundle (or anything on {@code collector.triggers}) in her hand slot. She follows as usual and
 * picks up every drop she can reach (LittleMaidReengaged's own item collecting, which asks the job what to take; a
 * collector takes everything), and goes for experience orbs within {@code collector.range}: what she collects goes to
 * her master, or to her own levels.
 *
 * <p>She doesn't fight while collecting. Her finds go into her inventory (never into the bundle), from where the porter
 * or the quartermaster take them on. The bundle itself is only held: she never opens or empties it, so what it holds
 * comes back with it when she is given something else to hold.
 */
public class CollectorMode extends EntityModeBase {

    public static final String MODE = "Collector";
    public static final String TRIGGER = "Collector:Trigger";
    /** Experience orbs within this of her are hers. */
    static final double ABSORB_SQ = 1.5 * 1.5;

    private int tick;

    public CollectorMode(EntityLittleMaid maid) {
        super(maid);
    }

    /**
     * Once, with no maid: the trigger list. LittleMaidReengaged's own {@code Trigger.ItemIds} config adds to it with
     * "collector:modid:name" entries.
     */
    @Override
    public void init() {
        Map<Item, ModeTrigger.Status> defaults = new HashMap<Item, ModeTrigger.Status>();
        for (String id : ModConfig.collector.triggers) {
            Item item = Registries.item(id);
            if (item != null) {
                defaults.put(item, ModeTrigger.Status.TRIGGER);
            }
        }
        ModeTriggerRegisterHelper.register(MODE, TRIGGER, defaults);
    }

    /** After LittleMaidReengaged's own jobs; never "xx00". */
    @Override
    public int priority() {
        return 6510;
    }

    @Override
    public void addEntityMode(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        owner.addMaidMode(MODE, new EntityAITasks[] {defaultMove, defaultTargeting});
    }

    @Override
    protected boolean isTriggerItem(String mode, ItemStack stack) {
        if (stack.isEmpty() || !MODE.equals(mode)) {
            return false;
        }
        // Every Tricky Trials bundle counts (plain and the sixteen <color>_bundle ids), by class, so an older config's
        // trigger list needs no new ids. A maid's own "not a trigger" choice for an item still wins.
        Class<?> bundle = bundleClass();
        return bundle != null ? owner.getModeTrigger().isTriggerable(TRIGGER, stack, bundle)
                : owner.getModeTrigger().isTriggerable(TRIGGER, stack);
    }

    private static boolean bundleLooked;
    private static Class<?> bundleClass;

    /** Tricky Trials' {@code ItemBundle}, or null without it. */
    static Class<?> bundleClass() {
        if (!bundleLooked) {
            bundleLooked = true;
            try {
                bundleClass = Class.forName("com.exiledradio.trickytrialsbackport.bundle.ItemBundle", false,
                        CollectorMode.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                bundleClass = null;
            }
        }
        return bundleClass;
    }

    @Override
    public boolean changeMode(EntityPlayer player) {
        if (isTriggerItem(MODE, owner.getHandSlotForModeChange())) {
            owner.setMaidMode(MODE);
            return true;
        }
        return false;
    }

    @Override
    public boolean setMode(String mode) {
        if (MODE.equals(mode)) {
            owner.setBloodsuck(false);
            owner.aiAttack.setEnable(false);
            owner.aiShooting.setEnable(false);
            return true;
        }
        return false;
    }

    @Override
    public int getNextEquipItem(String mode) {
        if (MODE.equals(mode) && isTriggerItem(mode, owner.getHandSlotForModeChange())) {
            return InventoryLittleMaid.handInventoryOffset;
        }
        return -1;
    }

    /** A collector takes any drop. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return !owner.isMaidWait();
    }

    @Override
    public void updateAITick(String mode) {
        if (!MODE.equals(mode) || owner.world.isRemote || owner.isMaidWait() || ++tick % 5 != 0) {
            return;
        }
        collectExperience(owner);
    }

    /**
     * Draws in orbs within range that no player is closer to, and takes those that reach her.
     *
     * @return the experience taken this time
     */
    public static int collectExperience(EntityLittleMaid maid) {
        double range = ModConfig.collector.range;
        List<EntityXPOrb> orbs = maid.world.getEntitiesWithinAABB(EntityXPOrb.class, maid.getEntityBoundingBox().grow(range));
        int taken = 0;
        for (EntityXPOrb orb : orbs) {
            if (orb.isDead || orb.delayBeforeCanPickup > 0) {
                continue;
            }
            double d = orb.getDistanceSq(maid);
            if (d <= ABSORB_SQ) {
                taken += orb.getXpValue();
                orb.setDead();
                continue;
            }
            EntityPlayer near = maid.world.getClosestPlayerToEntity(orb, 8.0);
            if (near != null && near.getDistanceSq(orb) < d) {
                continue;
            }
            Vec3d to = new Vec3d(maid.posX - orb.posX, maid.posY + maid.getEyeHeight() / 2.0 - orb.posY, maid.posZ - orb.posZ);
            double len = to.length();
            double pull = (1.0 - len / range);
            if (pull > 0.0) {
                pull = pull * pull * 0.1;
                orb.motionX += to.x / len * pull;
                orb.motionY += to.y / len * pull;
                orb.motionZ += to.z / len * pull;
            } else if (maid.getNavigator().noPath()) {
                maid.getNavigator().tryMoveToEntityLiving(orb, 1.0);
            }
        }
        if (taken > 0) {
            give(maid, taken);
        }
        return taken;
    }

    /**
     * An orb that touches any maid reaches her "avatar", the fake player she acts through, and LittleMaidReengaged's own
     * handler (normal priority) turns it into maid experience. For a collector it goes where her own collecting sends it
     * (her master, by default) instead: this runs first and cancels.
     */
    public static final class XpRedirect {
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.HIGH)
        public void onPickup(net.minecraftforge.event.entity.player.PlayerPickupXpEvent event) {
            if (!(event.getEntityPlayer() instanceof net.blacklab.lmr.entity.littlemaid.EntityLittleMaidAvatarMP)) {
                return;
            }
            EntityLittleMaid maid = ((net.blacklab.lmr.entity.littlemaid.EntityLittleMaidAvatarMP) event.getEntityPlayer()).getMaid();
            if (maid == null || maid.world.isRemote || !MODE.equals(maid.getMaidModeString())) {
                return;
            }
            EntityXPOrb orb = event.getOrb();
            give(maid, orb.getXpValue());
            orb.setDead();
            event.setCanceled(true);
        }
    }

    static void give(EntityLittleMaid maid, int xp) {
        EntityPlayer master = maid.getMaidMasterEntity();
        maid.world.playSound(null, maid.posX, maid.posY, maid.posZ, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS,
                0.1F, 0.5F * ((maid.getRNG().nextFloat() - maid.getRNG().nextFloat()) * 0.7F + 1.8F));
        if (ModConfig.collector.experienceToMaster && master != null && master.world == maid.world && master.isEntityAlive()) {
            master.addExperience(xp);
        } else {
            maid.addMaidExperience(xp);
        }
    }
}
