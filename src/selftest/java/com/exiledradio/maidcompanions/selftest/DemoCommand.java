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

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

/**
 * {@code /maiddemo <job>}: a maid, already contracted to the player who runs it (or the player a command block's
 * {@code execute @p} names), dressed and stocked for one job. Jobs: fencer, archer, medic, quartermaster, collector,
 * porter. Also {@code hurt} (hurts, starves and poisons you, for the medic) and {@code clear} (sends your maids away).
 */
public final class DemoCommand extends CommandBase {

    static final List<String> JOBS = Arrays.asList("fencer", "archer", "medic", "quartermaster", "collector", "porter", "hurt", "clear");

    @Override
    public String getName() {
        return "maiddemo";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/maiddemo <fencer|archer|medic|quartermaster|collector|porter|hurt|clear>";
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
        double a = player.getRNG().nextDouble() * Math.PI * 2;
        // Where the command points: the player, or an execute's coordinates.
        net.minecraft.util.math.Vec3d at = sender.getPositionVector();
        maid.setLocationAndAngles(at.x + Math.cos(a) * 1.5, at.y, at.z + Math.sin(a) * 1.5, player.rotationYaw, 0);
        player.world.spawnEntity(maid);
        maid.setFirstContract(player);
        maid.setMaidWait(false);
        maid.setFreedom(false);
        int slot = 0;
        maid.maidInventory.setInventorySlotContents(slot++, new ItemStack(Items.SUGAR, 32));
        ItemStack hand;
        String label;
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
            default: // porter
                // Empty hands: an escort working on her own around this spot.
                hand = ItemStack.EMPTY;
                label = "Porter";
                for (; slot < InventoryLittleMaid.maxInventorySize; slot++) {
                    maid.maidInventory.setInventorySlotContents(slot, new ItemStack(Blocks.COBBLESTONE, 64));
                }
                maid.setFreedom(true);
                break;
        }
        // Diamond armor, so a demo maid outlasts a wave (a bare maid has 20 health and no armor).
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        maid.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        maid.maidInventory.setInventorySlotContents(InventoryLittleMaid.handInventoryOffset, hand);
        maid.maidInventory.markDirty();
        maid.setCustomNameTag(label);
        maid.setAlwaysRenderNameTag(true);
        say(player, label + " is ready and contracted to you.");
    }

    private static void say(EntityPlayer player, String text) {
        player.sendMessage(new TextComponentString("[Maid demo] " + text));
    }
}
