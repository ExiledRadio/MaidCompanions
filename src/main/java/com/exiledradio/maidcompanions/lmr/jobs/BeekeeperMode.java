package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.Registries;
import com.exiledradio.maidcompanions.compat.BuzzyBees;
import com.exiledradio.maidcompanions.lmr.Maids;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * The Beekeeper job (Buzzy Bees Backport): a glass bottle in her hand. She goes to full hives and nests and fills a
 * bottle from her inventory with honey, or, with no spare bottles, shears off honeycomb with shears from her
 * inventory. As for a player, only hives with a campfire below unless {@code beekeeper.needsCampfire} is off; then the
 * bees come out of an unsmoked hive, but she never makes them angry.
 *
 * <p>The bottle in her hand stays: she fills the others she carries, and the last one in her hand only when there
 * are two or more.
 */
public class BeekeeperMode extends TriggerJob {

    public static final String MODE = "Beekeeper";

    public BeekeeperMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.beekeeper.triggers;
    }

    @Override
    public int priority() {
        return 6530;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(27, new Harvest(this));
    }

    /** The porter leaves her bottles and shears. */
    @Override
    public boolean isCancelPutChestItemStack(String mode, ItemStack stack, int slot) {
        return MODE.equals(mode) && (stack.getItem() == Items.GLASS_BOTTLE || stack.getItem() instanceof ItemShears);
    }

    /** A main-inventory slot with a spare glass bottle, the hand slot if it holds two or more, or -1. */
    static int bottleSlot(EntityLittleMaid maid) {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            if (maid.maidInventory.getStackInSlot(i).getItem() == Items.GLASS_BOTTLE) {
                return i;
            }
        }
        ItemStack hand = maid.maidInventory.getStackInSlot(InventoryLittleMaid.handInventoryOffset);
        return hand.getItem() == Items.GLASS_BOTTLE && hand.getCount() > 1 ? InventoryLittleMaid.handInventoryOffset : -1;
    }

    static int shearsSlot(EntityLittleMaid maid) {
        for (int i = 0; i < Maids.mainSlots(); i++) {
            if (maid.maidInventory.getStackInSlot(i).getItem() instanceof ItemShears) {
                return i;
            }
        }
        return -1;
    }

    /** A full hive she may take from now. */
    public static boolean ready(EntityLittleMaid maid, World world, BlockPos pos, IBlockState state) {
        if (!BuzzyBees.isHive(state.getBlock()) || BuzzyBees.honeyLevel(world, pos) < 5) {
            return false;
        }
        if (bottleSlot(maid) < 0 && shearsSlot(maid) < 0) {
            return false;
        }
        return !ModConfig.beekeeper.needsCampfire || BuzzyBees.smoked(world, pos);
    }

    /** Takes the honey of the hive at {@code pos}. @return whether she did */
    public static boolean harvest(EntityLittleMaid maid, BlockPos pos) {
        World world = maid.world;
        IBlockState state = world.getBlockState(pos);
        if (!ready(maid, world, pos, state) || !Work.mayUse(maid, pos, net.minecraft.util.EnumFacing.UP)) {
            return false;
        }
        boolean smoked = BuzzyBees.smoked(world, pos);
        int bottle = bottleSlot(maid);
        Item honey = Registries.item(BuzzyBees.MOD_ID + ":honey_bottle");
        if (bottle >= 0 && honey != null) {
            maid.maidInventory.decrStackSize(bottle, 1);
            Work.give(maid, new ItemStack(honey));
            world.playSound(null, maid.posX, maid.posY, maid.posZ, SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        } else {
            int shears = shearsSlot(maid);
            if (shears < 0) {
                return false;
            }
            BuzzyBees.dropHoneycomb(world, pos);
            Work.gather(maid, pos);
            ItemStack tool = maid.maidInventory.getStackInSlot(shears);
            if (tool.attemptDamageItem(1, maid.getRNG(), null)) {
                maid.maidInventory.setInventorySlotContents(shears, ItemStack.EMPTY);
            }
            SoundEvent shear = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(BuzzyBees.MOD_ID, "block.beehive.shear"));
            world.playSound(null, maid.posX, maid.posY, maid.posZ, shear != null ? shear : SoundEvents.ENTITY_SHEEP_SHEAR,
                    SoundCategory.NEUTRAL, 1.0F, 1.0F);
        }
        maid.maidInventory.markDirty();
        BuzzyBees.emptied(world, state, pos, smoked);
        com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
        maid.addMaidExperience(1.0F);
        return true;
    }

    static final class Harvest extends BlockWorkAI {
        private final BeekeeperMode job;

        Harvest(BeekeeperMode job) {
            super(job.owner);
            this.job = job;
        }

        @Override
        protected boolean active() {
            return job.working();
        }

        @Override
        protected int radius() {
            return ModConfig.beekeeper.range;
        }

        @Override
        protected int down() {
            return 4;
        }

        @Override
        protected int up() {
            return 8;
        }

        @Override
        protected double reachSq() {
            return 4.0 * 4.0;
        }

        @Override
        protected Iterable<BlockPos> candidates() {
            return tilesAround();
        }

        @Override
        protected boolean wanted(World world, BlockPos pos, IBlockState state) {
            return ready(maid, world, pos, state);
        }

        @Override
        protected boolean work(BlockPos pos) {
            harvest(maid, pos);
            return true;
        }
    }
}
