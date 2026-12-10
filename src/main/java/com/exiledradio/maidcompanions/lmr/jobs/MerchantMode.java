package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

import javax.annotation.Nullable;

/**
 * The Merchant job ("sells her surplus"): emeralds in her hand. She finds villagers within 16 blocks and sells them
 * what she carries: every offer that buys one item she has, for emeralds, she takes as a player would, through the
 * villager's own offer list ({@code getRecipes}, {@code useRecipe}), so its uses, restocking and experience apply
 * (Village &amp; Pillage's villagers too). She never sells her sugar or cake, what is in her hands or armor, or what
 * {@code merchant.keep} lists. The emeralds go into her inventory, and on to the porter.
 */
public class MerchantMode extends TriggerJob {

    public static final String MODE = "Merchant";
    static final double RANGE = 16;
    static final double REACH_SQ = 3.0 * 3.0;
    static final int SEARCH_EVERY = 100;
    static final int TRADE_EVERY = 20;
    static final int GIVE_UP = 300;

    public MerchantMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.merchant.triggers;
    }

    @Override
    public int priority() {
        return 6590;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(27, new Trade(this));
    }

    /** She doesn't pick up drops while trading: her inventory is her stock. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return false;
    }

    /** Whether she may sell this. */
    boolean forSale(ItemStack stack) {
        if (stack.isEmpty() || Maids.isContractFood(stack) || stack.getItem() == Items.EMERALD || isTriggerItem(MODE, stack)) {
            return false;
        }
        for (String id : ModConfig.merchant.keep) {
            Item item = Registries.item(id);
            if (item != null && item == stack.getItem()) {
                return false;
            }
        }
        return true;
    }

    /** How many of {@code want} she can sell (matching item, meta and tags). */
    int stock(ItemStack want) {
        int n = 0;
        for (int i = 0; i < Maids.mainSlots(); i++) {
            ItemStack s = owner.maidInventory.getStackInSlot(i);
            if (forSale(s) && sameKind(s, want)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** As a villager's trade slot matches: item, meta and tags (a missing tag on the offer matches any). */
    static boolean sameKind(ItemStack have, ItemStack want) {
        if (have.getItem() != want.getItem() || (want.getHasSubtypes() && have.getMetadata() != want.getMetadata())) {
            return false;
        }
        return !want.hasTagCompound() || ItemStack.areItemStackTagsEqual(have, want);
    }

    /** An offer she can take now: one item she has for emeralds, not used up. */
    @Nullable
    MerchantRecipe offer(IMerchant villager, EntityPlayer avatar) {
        MerchantRecipeList list = villager.getRecipes(avatar);
        if (list == null) {
            return null;
        }
        for (MerchantRecipe r : list) {
            if (!r.isRecipeDisabled() && !r.hasSecondItemToBuy() && r.getItemToSell().getItem() == Items.EMERALD
                    && stock(r.getItemToBuy()) >= r.getItemToBuy().getCount()) {
                return r;
            }
        }
        return null;
    }

    /** Takes the offer: the goods out of her inventory, the emeralds in, and the villager counts the trade. */
    void sell(IMerchant villager, MerchantRecipe r) {
        ItemStack want = r.getItemToBuy();
        int need = want.getCount();
        for (int i = 0; i < Maids.mainSlots() && need > 0; i++) {
            ItemStack s = owner.maidInventory.getStackInSlot(i);
            if (forSale(s) && sameKind(s, want)) {
                int n = Math.min(need, s.getCount());
                s.shrink(n);
                need -= n;
                if (s.isEmpty()) {
                    owner.maidInventory.setInventorySlotContents(i, ItemStack.EMPTY);
                }
            }
        }
        villager.useRecipe(r);
        if (villager instanceof net.minecraft.entity.Entity) {
            lastBuyer = (net.minecraft.entity.Entity) villager;
            sweepUntil = ticks() + SWEEP_TICKS;
        }
        takeTradeXp(villager);
        Work.give(owner, r.getItemToSell().copy());
        owner.maidInventory.markDirty();
        owner.addMaidExperience(0.5F);
    }

    /**
     * The green orbs a villager lets out on a trade are the trader's: hers, not loose for whoever walks by. They become her
     * experience, as an orb touching her would.
     */
    void takeTradeXp(IMerchant villager) {
        if (!(villager instanceof net.minecraft.entity.Entity)) {
            return;
        }
        net.minecraft.entity.Entity v = (net.minecraft.entity.Entity) villager;
        int xp = 0;
        for (net.minecraft.entity.item.EntityXPOrb orb : v.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityXPOrb.class,
                v.getEntityBoundingBox().grow(0.5))) {
            if (orb.ticksExisted <= SWEEP_TICKS && !orb.isDead) {
                xp += orb.getXpValue();
                orb.setDead();
            }
        }
        if (xp > 0) {
            tradeXp += xp;
            owner.addMaidExperience(xp);
            owner.playSound(net.minecraft.init.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.1F, 0.5F * ((owner.getRNG().nextFloat()
                    - owner.getRNG().nextFloat()) * 0.7F + 1.8F));
        }
    }

    /** Orbs can follow a trade by a tick or two (a villager's level-up bonus): she takes them that long after. */
    static final int SWEEP_TICKS = 5;
    @Nullable
    private net.minecraft.entity.Entity lastBuyer;
    private int sweepUntil;

    @Override
    public void onUpdate(String mode) {
        super.onUpdate(mode);
        if (lastBuyer != null && !owner.world.isRemote) {
            if (ticks() > sweepUntil || !lastBuyer.isEntityAlive()) {
                lastBuyer = null;
            } else {
                takeTradeXp((IMerchant) lastBuyer);
            }
        }
    }

    /** Trade experience taken, all merchants: for tests. */
    public static int tradeXp;

    /** Finds a villager with an offer for her goods, walks over, and sells, one trade a second. */
    static final class Trade extends EntityAIBase {
        private final MerchantMode job;
        private final EntityLittleMaid maid;
        @Nullable
        private EntityLiving villager;
        private int travel;
        private int wait;

        Trade(MerchantMode job) {
            this.job = job;
            this.maid = job.owner;
            setMutexBits(0);
        }

        @Override
        public boolean shouldExecute() {
            if (maid.world.isRemote || !job.working() || maid.maidAvatar == null) {
                return false;
            }
            if (villager != null) {
                return true;
            }
            if (maid.ticksExisted % SEARCH_EVERY != 0) {
                return false;
            }
            villager = find();
            return villager != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return villager != null && villager.isEntityAlive() && job.working();
        }

        @Override
        public void startExecuting() {
            travel = 0;
            wait = 0;
        }

        @Override
        public void resetTask() {
            villager = null;
        }

        @Nullable
        private EntityLiving find() {
            EntityLiving best = null;
            double bestD = RANGE * RANGE;
            for (EntityLiving e : maid.world.getEntitiesWithinAABB(EntityLiving.class, maid.getEntityBoundingBox().grow(RANGE),
                    e -> e instanceof IMerchant && e.isEntityAlive() && !e.isChild())) {
                double d = maid.getDistanceSq(e);
                if (d < bestD && Work.allowed(maid, e.getPosition()) && job.offer((IMerchant) e, maid.maidAvatar) != null) {
                    best = e;
                    bestD = d;
                }
            }
            return best;
        }

        @Override
        public void updateTask() {
            EntityLiving v = villager;
            if (v == null) {
                return;
            }
            maid.getLookHelper().setLookPositionWithEntity(v, 30.0F, 30.0F);
            if (maid.getDistanceSq(v) > REACH_SQ) {
                if (++travel > GIVE_UP) {
                    villager = null;
                } else if (travel % 10 == 1) {
                    maid.getNavigator().tryMoveToEntityLiving(v, 1.0);
                }
                return;
            }
            maid.getNavigator().clearPath();
            v.getLookHelper().setLookPositionWithEntity(maid, 30.0F, 30.0F);
            if (wait++ % TRADE_EVERY != 0) {
                return;
            }
            IMerchant m = (IMerchant) v;
            MerchantRecipe r = job.offer(m, maid.maidAvatar);
            if (r == null) {
                villager = null;
                return;
            }
            com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
            job.sell(m, r);
        }
    }
}
