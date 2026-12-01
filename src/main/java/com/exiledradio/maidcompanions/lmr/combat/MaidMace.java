package com.exiledradio.maidcompanions.lmr.combat;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.lmr.Triggers;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

import javax.annotation.Nullable;

/**
 * Maids fight with Tricky Trials Backport's mace (moved here from TT 1.1.2's {@code mace.LittleMaidMace}).
 *
 * <ul>
 *   <li><b>Fencer weapon</b>: the mace joins the fencer's default triggers, as a sword is.</li>
 *   <li><b>Smash</b>: a maid hits through her avatar with a mob damage source naming her, so TT's own damage rule
 *       (which reads the attacker's fall) already smashes when she really falls. Maids do not jump, so a hit also
 *       smashes at {@code smashChance} percent, as if from {@code smashHeight} blocks: the fall is made up before TT's
 *       handler and taken back after. The sound, the dust and the knockback around the target follow, as TT does for a
 *       player, and Wind Burst through TT's {@code WindBurst} when it is there; none of it ever reaches her master,
 *       other maids or anything she counts a friend.</li>
 * </ul>
 *
 * <p>Nothing here names a Tricky Trials class: the mace, its enchantment and its sounds are found by registry name, and
 * Wind Burst by reflection. With a Tricky Trials that still has its own maid code switched on (1.1.2), this stands
 * down, so a hit never smashes twice.
 */
public final class MaidMace {

    static final String TT = "trickytrialsbackport";
    private static final String[] MAID_CLASSES = {
            "net.blacklab.lmr.entity.littlemaid.EntityLittleMaid", // FirisPatch 9.x
            "net.blacklab.lmr.entity.EntityLittleMaid"             // 8.0.1
    };
    /** As TT's ItemMace: a fall past this smashes. */
    static final float SMASH_FALL = 1.5F;
    static final double SMASH_REACH = 3.5;
    static final float[] WIND_BURST = {1.2F, 1.75F, 2.2F};

    private static Class<?> maidClass;
    @Nullable
    private static Method iff;
    @Nullable
    private static Field avatarField;
    @Nullable
    static Item mace;
    @Nullable
    private static Enchantment windBurst;

    /** Maids whose current hit smashes, and whether the fall was made up. */
    private static final Map<EntityLivingBase, Boolean> SMASHING = new WeakHashMap<EntityLivingBase, Boolean>();

    private MaidMace() {
    }

    public static void install() {
        mace = com.exiledradio.maidcompanions.Registries.item(new ResourceLocation(TT, "mace"));
        if (mace == null || !ModConfig.mace.enabled) {
            return;
        }
        if (trickyTrialsStillHandlesMaids()) {
            MaidCompanions.LOGGER.warn("Tricky Trials Backport still has its own maid mace support switched on, so it handles "
                    + "maids and the mace. Update Tricky Trials, or set its mace > littleMaid > enabled to false.");
            mace = null;
            return;
        }
        windBurst = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(TT, "wind_burst"));
        for (String name : MAID_CLASSES) {
            try {
                maidClass = Class.forName(name, false, MaidMace.class.getClassLoader());
                break;
            } catch (ClassNotFoundException ignored) {
                // the other layout
            }
        }
        if (maidClass == null) {
            MaidCompanions.LOGGER.warn("No maid class found; the mace stays a player's weapon.");
            return;
        }
        try {
            iff = maidClass.getMethod("getIFF", Entity.class);
        } catch (NoSuchMethodException e) {
            iff = null;
        }
        try {
            avatarField = maidClass.getField("maidAvatar");
        } catch (NoSuchFieldException e) {
            avatarField = null;
        }
        try {
            String list = Triggers.addDefault("Fencer:Sword", "Sword", mace);
            MaidCompanions.LOGGER.info("Fencer maids take the mace ({}).", list);
        } catch (ReflectiveOperationException | RuntimeException e) {
            MaidCompanions.LOGGER.warn("Could not add the mace to the maids' fencer triggers; "
                    + "add \"fencer:trickytrialsbackport:mace\" to LittleMaidReengaged's Trigger.ItemIds config instead.", e);
        }
        MinecraftForge.EVENT_BUS.register(new MaidMace.Events());
    }

    /** Tricky Trials 1.1.2 has {@code mace.LittleMaidMace}; it runs unless its own switch is off. */
    static boolean trickyTrialsStillHandlesMaids() {
        try {
            Class.forName("com.exiledradio.trickytrialsbackport.mace.LittleMaidMace", false, MaidMace.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return false;
        }
        try {
            Class<?> config = Class.forName("com.exiledradio.trickytrialsbackport.ModConfig");
            Object maceCategory = config.getField("mace").get(null);
            Object maid = maceCategory.getClass().getField("littleMaid").get(maceCategory);
            return maid.getClass().getField("enabled").getBoolean(maid);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    /** Whether maids fight with the mace through this mod (false: no mace, switched off, or Tricky Trials does it). */
    public static boolean active() {
        return mace != null;
    }

    static boolean isMace(ItemStack stack) {
        return mace != null && !stack.isEmpty() && stack.getItem() == mace;
    }

    static boolean canSmash(EntityLivingBase attacker) {
        return attacker.fallDistance > SMASH_FALL && !attacker.isElytraFlying();
    }

    static boolean isMaid(@Nullable Entity e) {
        return e != null && maidClass != null && maidClass.isInstance(e);
    }

    /** Her master, other maids, her master's pets, and whatever her own friend-or-foe check calls a friend. */
    public static boolean isFriend(EntityLivingBase maid, Entity e) {
        if (e == maid) {
            return false;
        }
        EntityLivingBase master = maid instanceof EntityTameable ? ((EntityTameable) maid).getOwner() : null;
        if (e == master || isMaid(e)) {
            return true;
        }
        if (master != null && e instanceof EntityTameable && ((EntityTameable) e).getOwner() == master) {
            return true;
        }
        if (iff != null) {
            try {
                return (Boolean) iff.invoke(maid, e);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return false;
            }
        }
        return false;
    }

    /** Event handlers, registered only with LittleMaidReengaged and the mace both there. */
    public static final class Events {

        /** Before Tricky Trials' mace damage rule (HIGH): a chance smash makes up the fall it reads. */
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public void beforeMace(LivingHurtEvent event) {
            Entity direct = event.getSource().getImmediateSource();
            if (!isMaid(direct) || direct != event.getSource().getTrueSource() || direct.world.isRemote
                    || event.getSource().isProjectile() || event.getSource().isExplosion()) {
                return;
            }
            EntityLivingBase maid = (EntityLivingBase) direct;
            if (!isMace(maid.getHeldItemMainhand()) || isFriend(maid, event.getEntityLiving())) {
                return;
            }
            // The avatar's own fall never counts: the mace's hitEntity would smash for it, knocking back her friends.
            Entity avatar = avatar(maid);
            if (avatar != null) {
                avatar.fallDistance = 0.0F;
            }
            boolean made = false;
            if (!canSmash(maid)) {
                int chance = ModConfig.mace.smashChance;
                if (chance <= 0 || maid.getRNG().nextInt(100) >= chance) {
                    return;
                }
                maid.fallDistance = (float) Math.max(ModConfig.mace.smashHeight, SMASH_FALL + 0.01);
                made = true;
            }
            synchronized (SMASHING) {
                SMASHING.put(maid, made);
            }
        }

        /** After every other handler: the smash's sound, dust, knockback and Wind Burst, and the fall ends. */
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public void afterMace(LivingHurtEvent event) {
            Entity direct = event.getSource().getImmediateSource();
            if (!isMaid(direct)) {
                return;
            }
            EntityLivingBase maid = (EntityLivingBase) direct;
            Boolean made;
            synchronized (SMASHING) {
                made = SMASHING.remove(maid);
            }
            if (made == null) {
                return;
            }
            float fall = maid.fallDistance;
            maid.fallDistance = 0.0F;
            if (!made) {
                maid.motionY = 0.01;
                maid.velocityChanged = true;
            }
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            smash(maid, event.getEntityLiving(), maid.getHeldItemMainhand(), fall);
        }
    }

    @Nullable
    static Entity avatar(EntityLivingBase maid) {
        if (avatarField == null) {
            return null;
        }
        try {
            Object a = avatarField.get(maid);
            return a instanceof Entity ? (Entity) a : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @Nullable
    static SoundEvent sound(String name) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(TT, name));
    }

    /** The mace's hit effects, for a maid. */
    static void smash(final EntityLivingBase maid, EntityLivingBase target, ItemStack stack, float fall) {
        World world = maid.world;
        SoundEvent sound = sound(target.onGround ? (fall > 5.0F ? "item.mace.smash_ground_heavy" : "item.mace.smash_ground")
                : "item.mace.smash_air");
        if (sound != null && !maid.isSilent()) {
            world.playSound(null, maid.posX, maid.posY, maid.posZ, sound, maid.getSoundCategory(), 1.0F, 1.0F);
        }
        if (target.onGround) {
            BlockPos under = new BlockPos(target.posX, target.posY - 0.2, target.posZ);
            world.playEvent(2001, under, net.minecraft.block.Block.getStateId(world.getBlockState(under)));
        }
        knockback(world, maid, target, fall);

        int level = windBurst == null ? 0 : EnchantmentHelper.getEnchantmentLevel(windBurst, stack);
        if (level > 0) {
            float multiplier = level <= WIND_BURST.length ? WIND_BURST[level - 1] : 1.5F + 0.35F * (level - 1);
            WindBurstBridge.burst(world, maid, multiplier, new Predicate<Entity>() {
                @Override
                public boolean test(Entity e) {
                    return e != null && isFriend(maid, e);
                }
            });
        }
    }

    /** The smash's knockback around the target, sparing the maid's friends. */
    static void knockback(World world, EntityLivingBase maid, EntityLivingBase target, float fall) {
        double reach = SMASH_REACH;
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, target.getEntityBoundingBox().grow(reach))) {
            if (e == maid || e == target || e.isOnSameTeam(maid) || isFriend(maid, e)
                    || e instanceof EntityArmorStand && ((EntityArmorStand) e).hasMarker()
                    || e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()
                    || e.getDistanceSq(target) > reach * reach) {
                continue;
            }
            Vec3d away = new Vec3d(e.posX - target.posX, e.posY - target.posY, e.posZ - target.posZ);
            double resist = e.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
            double power = (reach - away.length()) * 0.7 * (fall > 5.0F ? 2 : 1) * (1.0 - resist);
            if (power <= 0.0) {
                continue;
            }
            Vec3d push = away.normalize().scale(power);
            e.addVelocity(push.x, 0.7, push.z);
            e.velocityChanged = true;
        }
    }

    /** Tricky Trials' {@code common.WindBurst}, reached by reflection; skipped when it is not there. */
    static final class WindBurstBridge {
        private static boolean looked;
        @Nullable
        private static Method burst;
        @Nullable
        private static Constructor<?> settings;

        private WindBurstBridge() {
        }

        static void burst(World world, EntityLivingBase maid, float multiplier, Predicate<Entity> spared) {
            if (!looked) {
                looked = true;
                try {
                    Class<?> wind = Class.forName("com.exiledradio.trickytrialsbackport.common.WindBurst");
                    Class<?> s = Class.forName("com.exiledradio.trickytrialsbackport.common.WindBurst$Settings");
                    settings = s.getConstructor(float.class, float.class, boolean.class, SoundEvent.class, boolean.class, Predicate.class);
                    burst = wind.getMethod("burst", World.class, Entity.class, double.class, double.class, double.class, s);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MaidCompanions.LOGGER.warn("Tricky Trials' wind burst was not found; a maid's Wind Burst mace only smashes.", e);
                }
            }
            SoundEvent sound = sound("entity.wind_charge.wind_burst");
            if (burst == null || settings == null || sound == null) {
                return;
            }
            try {
                Object s = settings.newInstance(3.5F, multiplier, true, sound, false, spared);
                burst.invoke(null, world, null, maid.posX, maid.posY, maid.posZ, s);
            } catch (ReflectiveOperationException | RuntimeException e) {
                MaidCompanions.LOGGER.warn("A maid's Wind Burst failed", e);
                burst = null;
            }
        }
    }
}
