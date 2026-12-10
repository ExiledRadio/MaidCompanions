package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.Registries;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTrigger;
import net.blacklab.lmr.entity.littlemaid.trigger.ModeTriggerRegisterHelper;
import net.blacklab.lmr.inventory.InventoryLittleMaid;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * A job picked by what she holds, that doesn't fight: the trigger selector "{@code <mode>:Trigger}" filled from a
 * config list (LittleMaidReengaged's own {@code Trigger.ItemIds} adds more), the item kept in her hand, and her
 * fighting switched off. Subclasses add their goals in {@link #addGoals}.
 */
public abstract class TriggerJob extends EntityModeBase {

    private final String mode;
    private final String trigger;

    protected TriggerJob(EntityLittleMaid maid, String mode) {
        super(maid);
        this.mode = mode;
        this.trigger = mode + ":Trigger";
    }

    /** The config's trigger item ids. */
    protected abstract String[] triggerIds();

    /** Items of this class count too (all tiers of a tool), or null. */
    @Nullable
    protected Class<?> triggerClass() {
        return null;
    }

    /** Adds this job's goals to the task list every job but Wild uses. */
    protected abstract void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting);

    public final String mode() {
        return mode;
    }

    /** Whether she is in this job, contracted and not told to wait. */
    /** Her ticks since this job was made: counted here, as the world counts an entity's own age outside {@code onUpdate}. */
    private int ticks;

    @Override
    public void onUpdate(String mode) {
        super.onUpdate(mode);
        ticks++;
    }

    public final int ticks() {
        return ticks;
    }

    protected final boolean working() {
        return mode.equals(owner.getMaidModeString()) && owner.isContractEX() && !owner.isMaidWaitEx();
    }

    @Override
    public void init() {
        Map<Item, ModeTrigger.Status> defaults = new HashMap<Item, ModeTrigger.Status>();
        for (String id : triggerIds()) {
            Item item = Registries.item(id);
            if (item != null) {
                defaults.put(item, ModeTrigger.Status.TRIGGER);
            }
        }
        ModeTriggerRegisterHelper.register(mode, trigger, defaults);
    }

    @Override
    public final void addEntityMode(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        owner.addMaidMode(mode, new EntityAITasks[] {defaultMove, targeting(defaultTargeting)});
        addGoals(defaultMove, defaultTargeting);
    }

    /** The targeting task list this job uses; the shared one unless the job fights. */
    protected EntityAITasks targeting(EntityAITasks defaultTargeting) {
        return defaultTargeting;
    }

    @Override
    protected boolean isTriggerItem(String mode, ItemStack stack) {
        if (stack.isEmpty() || !this.mode.equals(mode)) {
            return false;
        }
        Class<?> c = triggerClass();
        return c != null ? owner.getModeTrigger().isTriggerable(trigger, stack, c) : owner.getModeTrigger().isTriggerable(trigger, stack);
    }

    @Override
    public boolean changeMode(EntityPlayer player) {
        if (isTriggerItem(mode, owner.getHandSlotForModeChange())) {
            owner.setMaidMode(mode);
            return true;
        }
        return false;
    }

    @Override
    public boolean setMode(String mode) {
        if (this.mode.equals(mode)) {
            owner.setBloodsuck(false);
            owner.aiAttack.setEnable(false);
            owner.aiShooting.setEnable(false);
            return true;
        }
        return false;
    }

    @Override
    public int getNextEquipItem(String mode) {
        if (this.mode.equals(mode) && isTriggerItem(mode, owner.getHandSlotForModeChange())) {
            return InventoryLittleMaid.handInventoryOffset;
        }
        return -1;
    }

    /** She picks up drops while working. */
    @Override
    public boolean checkItemStack(ItemStack stack) {
        return !owner.isMaidWait();
    }
}
