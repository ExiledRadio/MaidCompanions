package com.exiledradio.maidcompanions.lmr.jobs;

import com.exiledradio.maidcompanions.ModConfig;
import com.exiledradio.maidcompanions.compat.TrickyTrials;

import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMHurtByTarget;
import net.blacklab.lmr.entity.littlemaid.ai.target.EntityAILMNearestAttackableTarget;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;

import javax.annotation.Nullable;

/**
 * The Lancer job (Tricky Trials Backport): a spear in her hand. She picks targets as a Fencer does, and fights with
 * Tricky Trials' own spear goal, the one its zombies use: she runs at the target with the spear held out, the charge
 * hits by speed, she backs off and charges again. Up close LittleMaidReengaged's own melee jabs with the spear.
 */
public class LancerMode extends TriggerJob {

    public static final String MODE = "Lancer";
    /** Ahead of LittleMaidReengaged's melee (6), which shares the move and look mutex. */
    static final int CHARGE_PRIORITY = 5;

    public LancerMode(EntityLittleMaid maid) {
        super(maid, MODE);
    }

    @Override
    protected String[] triggerIds() {
        return ModConfig.lancer.triggers;
    }

    @Nullable
    @Override
    protected Class<?> triggerClass() {
        return TrickyTrials.spearItem();
    }

    @Override
    public int priority() {
        return 6560;
    }

    /** Her own targeting, as the Fencer's: whoever hurts her or her master, then the nearest hostile. */
    @Override
    protected EntityAITasks targeting(EntityAITasks defaultTargeting) {
        EntityAITasks t = new EntityAITasks(owner.world.profiler);
        t.addTask(1, new EntityAILMHurtByTarget(owner, false));
        t.addTask(2, new EntityAILMNearestAttackableTarget<EntityLivingBase>(owner, EntityLivingBase.class, 0, true));
        return t;
    }

    @Override
    protected void addGoals(EntityAITasks defaultMove, EntityAITasks defaultTargeting) {
        defaultMove.addTask(CHARGE_PRIORITY, new Charge(this, TrickyTrials.spearGoal(owner)));
    }

    /** She fights: melee on, as a Fencer. */
    @Override
    public boolean setMode(String mode) {
        if (MODE.equals(mode)) {
            owner.setBloodsuck(false);
            owner.aiAttack.setEnable(true);
            owner.aiShooting.setEnable(false);
            return true;
        }
        return false;
    }

    /** Tricky Trials' spear goal, only while she is a Lancer (the move task list is every job's). */
    static final class Charge extends EntityAIBase {
        private final LancerMode job;
        private final EntityAIBase spear;

        Charge(LancerMode job, EntityAIBase spear) {
            this.job = job;
            this.spear = spear;
            setMutexBits(spear.getMutexBits());
        }

        @Override
        public boolean shouldExecute() {
            return !job.owner.world.isRemote && job.working() && spear.shouldExecute();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return job.working() && spear.shouldContinueExecuting();
        }

        @Override
        public boolean isInterruptible() {
            return spear.isInterruptible();
        }

        @Override
        public void startExecuting() {
            spear.startExecuting();
        }

        @Override
        public void resetTask() {
            spear.resetTask();
        }

        @Override
        public void updateTask() {
            spear.updateTask();
        }
    }
}
