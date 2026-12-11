package com.exiledradio.maidcompanions.lmr;

import com.exiledradio.maidcompanions.ModConfig;

import net.blacklab.lmr.config.LMRConfig;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFirework;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A maid following a player keeps their hotbar stocked: when a stack there is down to the threshold, she tops it up
 * from a matching stack (same item, damage and tags) in her own inventory.
 *
 * <p>What she tops up is hers to pick: whatever is in her first few inventory slots ({@code quartermaster.pickSlots},
 * 4). With nothing there (her sugar and cake don't count), she tops up what is on the {@code quartermaster.items} list.
 *
 * <p>She never hands over sugar or cake (her contract), arrows while she is an archer, or light blocks while she is a
 * torch layer. Checked every two seconds, one player at a time on their own tick.
 */
public final class Quartermaster {

    static final int PERIOD = 40;
    /** The hotbar, then the offhand. */
    static final int OFFHAND = 40;

    private String[] parsedFrom;
    private final List<String> groups = new ArrayList<String>();
    private final List<Object[]> ids = new ArrayList<Object[]>();

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote || !ModConfig.quartermaster.enabled
                || player.ticksExisted % PERIOD != 7 || player.isSpectator() || player.isDead) {
            return;
        }
        restock(player);
    }

    /** One pass for one player. @return how many items were handed over */
    public int restock(EntityPlayer player) {
        List<EntityLittleMaid> maids = Maids.followingNear(player, ModConfig.quartermaster.range);
        if (maids.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot <= 9; slot++) {
            int index = slot == 9 ? OFFHAND : slot;
            ItemStack stack = player.inventory.getStackInSlot(index);
            if (stack.isEmpty() || !stack.isStackable() || stack.getCount() > ModConfig.quartermaster.threshold) {
                continue;
            }
            for (EntityLittleMaid maid : maids) {
                if (!wantedBy(maid, stack)) {
                    continue;
                }
                int need = stack.getMaxStackSize() - stack.getCount();
                if (need <= 0) {
                    break;
                }
                int given = give(maid, stack, need);
                if (given > 0) {
                    total += given;
                    stack.grow(given);
                    player.inventory.markDirty();
                    com.exiledradio.maidcompanions.lmr.Maids.swing(maid);
                    player.world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_ITEM_PICKUP,
                            SoundCategory.PLAYERS, 0.2F, ((player.getRNG().nextFloat() - player.getRNG().nextFloat()) * 0.7F + 1.0F) * 2.0F);
                    if (ModConfig.quartermaster.message) {
                        player.sendStatusMessage(new TextComponentTranslation("maidcompanions.quartermaster.gave",
                                maid.getDisplayName(), given, stack.getTextComponent()), true);
                    }
                }
            }
        }
        return total;
    }

    /** Takes up to {@code need} of {@code like} from her main slots. @return how many */
    static int give(EntityLittleMaid maid, ItemStack like, int need) {
        if (Maids.isContractFood(like) || keepsForJob(maid, like)) {
            return 0;
        }
        int given = 0;
        for (int i = 0; i < Maids.mainSlots() && given < need; i++) {
            ItemStack have = maid.maidInventory.getStackInSlot(i);
            if (have.isEmpty() || !ItemStack.areItemsEqual(have, like) || !ItemStack.areItemStackTagsEqual(have, like)) {
                continue;
            }
            int n = Math.min(need - given, have.getCount());
            have.shrink(n);
            if (have.isEmpty()) {
                maid.maidInventory.setInventorySlotContents(i, ItemStack.EMPTY);
            }
            given += n;
        }
        if (given > 0) {
            maid.maidInventory.markDirty();
        }
        return given;
    }

    /** What her current job runs on. */
    static boolean keepsForJob(EntityLittleMaid maid, ItemStack stack) {
        String mode = maid.getMaidModeString();
        if (("Archer".equals(mode) || "Blazingstar".equals(mode))
                && (stack.getItem() instanceof ItemArrow || LMRConfig.isCfgArrowItemStack(stack))) {
            return true;
        }
        return "TorchLayer".equals(mode) && isLight(stack);
    }

    /** What she tops up: what her first slots hold, or with nothing there, the list. */
    boolean wantedBy(EntityLittleMaid maid, ItemStack stack) {
        boolean picked = false;
        for (int i = 0; i < Math.min(ModConfig.quartermaster.pickSlots, Maids.mainSlots()); i++) {
            ItemStack pick = maid.maidInventory.getStackInSlot(i);
            if (pick.isEmpty() || Maids.isContractFood(pick)) {
                continue;
            }
            picked = true;
            if (ItemStack.areItemsEqual(pick, stack) && ItemStack.areItemStackTagsEqual(pick, stack)) {
                return true;
            }
        }
        return !picked && wanted(stack);
    }

    boolean wanted(ItemStack stack) {
        parse();
        Item item = stack.getItem();
        for (String g : groups) {
            if ("#torch".equals(g) && isLight(stack)
                    || "#arrow".equals(g) && item instanceof ItemArrow
                    || "#food".equals(g) && item instanceof ItemFood
                    || "#block".equals(g) && item instanceof ItemBlock && !isLight(stack)
                    || "#firework".equals(g) && item instanceof ItemFirework) {
                return true;
            }
        }
        for (Object[] id : ids) {
            if (id[0] == item && ((Integer) id[1] < 0 || (Integer) id[1] == stack.getMetadata())) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    static boolean isLight(ItemStack stack) {
        if (!(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        Block block = ((ItemBlock) stack.getItem()).getBlock();
        return block.getDefaultState().getLightValue() > 0;
    }

    private void parse() {
        String[] now = ModConfig.quartermaster.items;
        if (Arrays.equals(now, parsedFrom)) {
            return;
        }
        parsedFrom = now.clone();
        groups.clear();
        ids.clear();
        for (String s : now) {
            String e = s.trim();
            if (e.startsWith("#")) {
                groups.add(e.toLowerCase(java.util.Locale.ROOT));
                continue;
            }
            String[] p = e.split(":");
            if (p.length < 2) {
                continue;
            }
            Item item = com.exiledradio.maidcompanions.Registries.item(new ResourceLocation(p[0], p[1]));
            if (item == null) {
                continue;
            }
            int meta = -1;
            if (p.length > 2) {
                try {
                    meta = Integer.parseInt(p[2]);
                } catch (NumberFormatException ignored) {
                    meta = -1;
                }
            }
            ids.add(new Object[] {item, meta});
        }
    }
}
