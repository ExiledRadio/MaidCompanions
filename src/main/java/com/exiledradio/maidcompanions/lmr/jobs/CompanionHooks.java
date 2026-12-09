package com.exiledradio.maidcompanions.lmr.jobs;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.mode.EntityModeBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Not a job a maid can take: a place to add our AI goals to every maid as she is built. LittleMaidReengaged hands each
 * job its default task lists while it sets up a new maid, before any goal runs, which is the one safe time to add a
 * goal (editing a task list from a running goal deletes entities).
 *
 * <p>Adds {@link StorageDepositAI} to the default movement tasks, which every job but Wild uses.
 */
public class CompanionHooks extends EntityModeBase {

    public CompanionHooks(EntityLittleMaid maid) {
        super(maid);
    }

    /** Last of all; never "xx00", which LittleMaidReengaged reserves. */
    @Override
    public int priority() {
        return 9990;
    }

    @Override
    public void addEntityMode(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        // Above following (31), wandering (33) and the home pull (32); below item collecting (22) and LittleMaidReengaged's
        // own chest search (4), so a vanilla chest it can use always comes first.
        defaultMove.addTask(29, new StorageDepositAI(owner));
        // Farmer maids: the harvests LittleMaidReengaged's Farmer leaves alone.
        defaultMove.addTask(28, new FarmerHarvest(owner));
        // The Guard stance's leash: drops a target that has drawn her away from her master.
        defaultMove.addTask(3, new com.exiledradio.maidcompanions.lmr.combat.GuardStance.Leash(owner));
        // The Patrol stance: ahead of the home pull (32) and wandering (33), behind her fighting goals.
        defaultMove.addTask(30, new com.exiledradio.maidcompanions.lmr.combat.PatrolStance.Walk(owner));
    }

    @Override
    public boolean changeMode(EntityPlayer player) {
        return false;
    }

    @Override
    public boolean setMode(String mode) {
        return false;
    }
}
