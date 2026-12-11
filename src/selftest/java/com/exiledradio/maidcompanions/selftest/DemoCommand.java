package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.Registries;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

import com.exiledradio.maidcompanions.lmr.combat.GuardStance;
import com.exiledradio.maidcompanions.lmr.jobs.MinerMode;
import com.exiledradio.maidcompanions.lmr.jobs.PorterMode;
import com.exiledradio.maidcompanions.lmr.jobs.SorterMode;

import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

/**
 * {@code /maiddemo <job>}: a maid, already contracted to the player who runs it (or the player a command block's
 * {@code execute @p} names), dressed and stocked for one job. Following jobs: fencer, archer, medic, quartermaster,
 * collector, lancer, harpooner, guard. Station jobs work on their own (freedom mode) where the command points: porter
 * (delivers to the nearest container), worker (a full load of cobblestone for the porter to fetch), patrol, harvester, rancher, beekeeper, archaeologist, sorter, merchant, miner; each readies its station's blocks
 * within 10 blocks (fills hives with honey, puts finds in suspicious sand, takes a trapped chest as the sorter's input,
 * gives a villager wheat and carrot offers, starts the miner's strip mine south). Also {@code hurt} (hurts, starves
 * and poisons you, for the medic) and {@code clear} (sends your maids away).
 */
public final class DemoCommand extends CommandBase {

    static final List<String> JOBS = Arrays.asList("fencer", "archer", "medic", "quartermaster", "collector", "porter",
            "lancer", "harpooner", "guard", "patrol", "harvester", "rancher", "beekeeper", "archaeologist", "sorter", "merchant",
            "miner", "worker", "hurt", "clear");
    static final int STATION = 10;

    @Override
    public String getName() {
        return "maiddemo";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/maiddemo <" + String.join("|", JOBS) + ">";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, JOBS) : java.util.Collections.<String>emptyList();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1 || !JOBS.contains(args[0])) {
            throw new WrongUsageException(getUsage(sender));
        }
        Entity who = sender.getCommandSenderEntity();
        if (!(who instanceof EntityPlayer)) {
            throw new CommandException("Run it as a player (from a command block: execute @p ~ ~ ~ maiddemo " + args[0] + ")");
        }
        EntityPlayer player = (EntityPlayer) who;
        String job = args[0];
        if ("hurt".equals(job)) {
            player.setHealth(6.0F);
            player.getFoodStats().setFoodLevel(8);
            player.addPotionEffect(new PotionEffect(MobEffects.POISON, 200));
            say(player, "You are hurt, hungry and poisoned. A maid following you will help.");
            return;
        }
        if ("clear".equals(job)) {
            int n = 0;
            for (EntityLittleMaid m : player.world.getEntitiesWithinAABB(EntityLittleMaid.class, player.getEntityBoundingBox().grow(96))) {
                if (m.isMaidContractOwner(player)) {
                    m.setDead();
                    n++;
                }
            }
            say(player, "Sent " + n + " maids away.");
            return;
        }
        EntityLittleMaid maid = new EntityLittleMaid(player.world);
        // Where the command points: the player, or an execute's coordinates (a station: exactly there).
        net.minecraft.util.math.Vec3d at = sender.getPositionVector();
        boolean station = STATIONS.contains(job);
        double a = player.getRNG().nextDouble() * Math.PI * 2;
        double r = station ? 0.0 : 1.5;
        maid.setLocationAndAngles(at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r, player.rotationYaw, 0);
        player.world.spawnEntity(maid);
        maid.setFirstContract(player);
        maid.setMaidWait(false);
        maid.setFreedom(false);
        int slot = 0;
        maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.SUGAR, 32));
        ItemStack hand;
        ItemStack offhand = ItemStack.EMPTY;
        String label;
        BlockPos here = new BlockPos(at);
        switch (job) {
            case "fencer": {
                Item mace = Registries.item("trickytrialsbackport:mace");
                hand = new ItemStack(mace != null ? mace : Items.IRON_SWORD);
                label = mace != null ? "Mace Fencer" : "Fencer";
                break;
            }
            case "archer": {
                Item crossbow = Registries.item("villagerbackport:crossbow");
                hand = new ItemStack(crossbow != null ? crossbow : Items.BOW);
                label = crossbow != null ? "Crossbow Archer" : "Archer";
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.ARROW, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.ARROW, 64));
                break;
            }
            case "medic":
                hand = new ItemStack(Items.IRON_SWORD);
                label = "Field Medic";
                maid.maidInventory.setInventorySlotContents(slot++,
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION, 1), PotionTypes.STRONG_HEALING));
                maid.maidInventory.setInventorySlotContents(slot++,
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION, 1), PotionTypes.STRONG_HEALING));
                maid.maidInventory.setInventorySlotContents(slot++,
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM, 1), PotionTypes.HEALING));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.MILK_BUCKET));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.MILK_BUCKET));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.BREAD, 16));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.COOKED_BEEF, 16));
                break;
            case "quartermaster":
                hand = new ItemStack(Items.IRON_SWORD);
                label = "Quartermaster";
                // Her first four slots pick what she tops up: these four. Her sugar goes last.
                maid.maidInventory.setInventorySlotContents(InventoryLittleMaid.maxInventorySize - 1, maid.maidInventory.getStackInSlot(0));
                slot = 0;
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Blocks.TORCH, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.ARROW, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Blocks.COBBLESTONE, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.BREAD, 64));
                break;
            case "collector": {
                Item bundle = Registries.item("trickytrialsbackport:bundle");
                hand = new ItemStack(bundle != null ? bundle : Item.getItemFromBlock(Blocks.HOPPER));
                label = "Collector";
                break;
            }
            case "lancer": {
                Item spear = Registries.item("trickytrialsbackport:iron_spear");
                hand = new ItemStack(spear != null ? spear : Items.IRON_SWORD);
                label = spear != null ? "Lancer" : "Fencer (no Tricky Trials)";
                break;
            }
            case "harpooner": {
                Item trident = Registries.item("updateaquaticbackport:trident");
                hand = new ItemStack(trident != null ? trident : Items.BOW);
                label = trident != null ? "Harpooner" : "Archer (no Update Aquatic)";
                if (trident == null) {
                    maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.ARROW, 64));
                }
                break;
            }
            case "guard":
                hand = new ItemStack(Items.IRON_SWORD);
                offhand = new ItemStack(Items.SHIELD);
                label = "Guard";
                break;
            case "patrol":
                hand = new ItemStack(Items.IRON_SWORD);
                offhand = new ItemStack(Items.BANNER, 1, 1);
                label = "Patrol";
                break;
            case "harvester":
                hand = new ItemStack(Items.IRON_HOE);
                label = "Harvester";
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.WHEAT_SEEDS, 32));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.NETHER_WART, 16));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.DYE, 16, 3));
                break;
            case "rancher":
                hand = new ItemStack(Items.LEAD);
                label = "Rancher";
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.WHEAT, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.WHEAT_SEEDS, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.CARROT, 64));
                break;
            case "beekeeper":
                hand = new ItemStack(Items.GLASS_BOTTLE, 16);
                label = "Beekeeper";
                fillHives(player.world, here);
                break;
            case "archaeologist": {
                Item brush = Registries.item("trailsandtalesbackport:brush");
                hand = brush != null ? new ItemStack(brush) : ItemStack.EMPTY;
                label = "Archaeologist";
                bury(player.world, here);
                break;
            }
            case "sorter":
                hand = new ItemStack(Blocks.CHEST);
                label = "Sorter";
                break;
            case "merchant":
                hand = new ItemStack(Items.EMERALD);
                label = "Merchant";
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.WHEAT, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.WHEAT, 64));
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.CARROT, 64));
                offers(player.world, here);
                break;
            case "miner":
                hand = new ItemStack(Items.DIAMOND_PICKAXE);
                label = "Miner";
                maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Blocks.TORCH, 64));
                break;
            case "porter":
                hand = new ItemStack(Items.CHEST_MINECART);
                label = "Porter";
                break;
            default: // worker
                // Empty hands: an escort working on her own around this spot, full, for the porter.
                hand = ItemStack.EMPTY;
                label = "Worker";
                for (; slot < InventoryLittleMaid.maxInventorySize; slot++) {
                    maid.maidInventory.setInventorySlotContents(slot, new ItemStack(Blocks.COBBLESTONE, 64));
                }
                break;
        }
        // Diamond armor, so a demo maid outlasts a wave (a bare maid has 20 health and no armor).
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        maid.maidInventory.setInventorySlotContents(InventoryLittleMaid.handInventoryOffset, hand);
        maid.maidInventory.setInventorySlotContents(GuardStance.OFFHAND_SLOT, offhand);
        maid.maidInventory.markDirty();
        maid.setCustomNameTag(label);
        maid.setAlwaysRenderNameTag(true);
        if (station) {
            // Her job comes from her hand on her next updates; a station job needs it now, to work on its own.
            for (int i = 0; i < 40; i++) {
                maid.onUpdate();
            }
            maid.setLocationAndAngles(at.x, at.y, at.z, player.rotationYaw, 0);
            maid.setFreedom(true);
            EntityModeBase mode = maid.jobController.getActiveModeClass();
            if (mode instanceof SorterMode) {
                BlockPos input = find(player.world, here, Blocks.TRAPPED_CHEST);
                ((SorterMode) mode).setInput(input);
            } else if (mode instanceof PorterMode) {
                ((PorterMode) mode).setDropoff(findContainer(player.world, here));
            } else if (mode instanceof MinerMode) {
                ((MinerMode) mode).strip(new BlockPos(maid), EnumFacing.SOUTH);
            }
        }
        say(player, label + " is ready and contracted to you" + (station ? ", working here on her own (" + maid.getMaidModeString() + ")." : "."));
    }

    static final List<String> STATIONS = Arrays.asList("porter", "worker", "patrol", "harvester", "rancher", "beekeeper", "archaeologist",
            "sorter", "merchant", "miner");

    private static Iterable<BlockPos> around(BlockPos at) {
        return BlockPos.getAllInBox(at.add(-STATION, -4, -STATION), at.add(STATION, 6, STATION));
    }

    @Nullable
    private static BlockPos find(World world, BlockPos at, Block block) {
        for (BlockPos p : around(at)) {
            if (world.getBlockState(p).getBlock() == block) {
                return p.toImmutable();
            }
        }
        return null;
    }

    /** The nearest container (anything with an item handler) near, or null. */
    @Nullable
    private static BlockPos findContainer(World world, BlockPos at) {
        BlockPos best = null;
        for (BlockPos p : around(at)) {
            if (SorterMode.handler(world, p) != null && (best == null || p.distanceSq(at) < best.distanceSq(at))) {
                best = p.toImmutable();
            }
        }
        return best;
    }

    /** Every beehive near: full of honey. */
    private static void fillHives(World world, BlockPos at) {
        for (BlockPos p : around(at)) {
            TileEntity te = world.getTileEntity(p);
            if (te == null) {
                continue;
            }
            try {
                te.getClass().getMethod("setHoneyLevel", int.class).invoke(te, 5);
            } catch (ReflectiveOperationException ignored) {
                // not a hive
            }
        }
    }

    /** Every suspicious block near: something to find in it. */
    private static void bury(World world, BlockPos at) {
        Item[] finds = {Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.BONE, Items.GOLD_NUGGET};
        int i = 0;
        for (BlockPos p : around(at)) {
            TileEntity te = world.getTileEntity(p);
            if (te == null) {
                continue;
            }
            try {
                te.getClass().getMethod("setItem", ItemStack.class).invoke(te, new ItemStack(finds[i++ % finds.length]));
            } catch (ReflectiveOperationException ignored) {
                // not suspicious sand
            }
        }
    }

    /** The villagers near buy wheat and carrots for emeralds, many times over. */
    private static void offers(World world, BlockPos at) {
        for (EntityVillager v : world.getEntitiesWithinAABB(EntityVillager.class, new AxisAlignedBB(at).grow(STATION))) {
            MerchantRecipeList list = new MerchantRecipeList();
            list.add(new MerchantRecipe(new ItemStack(Items.WHEAT, 20), ItemStack.EMPTY, new ItemStack(Items.EMERALD), 0, 999));
            list.add(new MerchantRecipe(new ItemStack(Items.CARROT, 22), ItemStack.EMPTY, new ItemStack(Items.EMERALD), 0, 999));
            ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, v, list, "field_70963_i");
        }
    }

    private static void say(EntityPlayer player, String text) {
        player.sendMessage(new TextComponentString("[Maid demo] " + text));
    }
}
