package com.exiledradio.maidcompanions.lmr.client;

import com.exiledradio.maidcompanions.MaidCompanions;
import com.exiledradio.maidcompanions.compat.TrailsAndTales;

import firis.lmlib.api.client.renderer.LMRenderMultiModel;
import firis.lmmm.api.model.ModelLittleMaidBase;
import net.blacklab.lmr.client.renderer.layer.LayerHeldItemLittleMaid;
import net.blacklab.lmr.entity.littlemaid.EntityLittleMaid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * How a maid holds two of our jobs' tools, on the client. LittleMaidReengaged draws every held item at a player's size
 * from her hand, so a shield comes out nearly as tall as she is and turned with her arm. Here her held-item layer is
 * swapped for one that leaves the offhand shield out, and a second layer draws it upright at her side, sized to her.
 * The same layer wags a brush side to side while she brushes.
 *
 * <p>Only for LittleMaidReengaged's own maid model family ({@link ModelLittleMaidBase}): with any other model her
 * shield is drawn as before.
 */
@SideOnly(Side.CLIENT)
public final class MaidLayers {

    /** The shield's size against a player's: about her proportion of one. */
    static final float SHIELD_SCALE = 0.55F;
    /** A brush wags this long after each stroke (her strokes come every 10 ticks). */
    static final int BRUSHING_TICKS = 14;

    private static Field maidModel;

    private MaidLayers() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void install() {
        Render<?> render = Minecraft.getMinecraft().getRenderManager().entityRenderMap.get(EntityLittleMaid.class);
        if (!(render instanceof LMRenderMultiModel)) {
            MaidCompanions.LOGGER.warn("No LittleMaidReengaged maid renderer found: maid shields and brushes draw as before.");
            return;
        }
        LMRenderMultiModel<? extends EntityLiving> maids = (LMRenderMultiModel<? extends EntityLiving>) render;
        try {
            maidModel = firis.lmlib.api.client.model.LMModelLittleMaid.class.getDeclaredField("maidModel");
            maidModel.setAccessible(true);
            List<LayerRenderer<?>> layers = ObfuscationReflectionHelper.getPrivateValue(RenderLivingBase.class, (RenderLivingBase) render,
                    "field_177097_h");
            boolean swapped = false;
            for (int i = 0; i < layers.size(); i++) {
                if (layers.get(i).getClass() == LayerHeldItemLittleMaid.class) {
                    layers.set(i, new HeldItems(maids));
                    swapped = true;
                }
            }
            if (!swapped) {
                MaidCompanions.LOGGER.warn("LittleMaidReengaged's held-item layer has changed: maid shields and brushes draw as before.");
                return;
            }
            layers.add(new Shield(maids));
        } catch (Exception e) {
            MaidCompanions.LOGGER.warn("Couldn't add the maid shield and brush layers: {}", e.toString());
        }
    }

    /** Whether her model is LittleMaidReengaged's own kind, with a body to hang the shield on. */
    static boolean standardModel(LMRenderMultiModel<?> render) {
        try {
            return maidModel != null && maidModel.get(render.modelMain) instanceof ModelLittleMaidBase;
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    static boolean isShield(ItemStack stack, EntityLivingBase holder) {
        return !stack.isEmpty() && stack.getItem().isShield(stack, holder);
    }

    static boolean isBrush(ItemStack stack) {
        Class<?> brush = stack.isEmpty() ? null : TrailsAndTales.brushItem();
        return brush != null && brush.isInstance(stack.getItem());
    }

    /** LittleMaidReengaged's held items, less a shield drawn by {@link Shield}, with a wagging brush. */
    static final class HeldItems extends LayerHeldItemLittleMaid {
        private final LMRenderMultiModel<? extends EntityLiving> render;
        /** Each maid's last stroke seen, by her age. */
        private final Map<EntityLivingBase, Integer> strokes = new WeakHashMap<EntityLivingBase, Integer>();

        HeldItems(LMRenderMultiModel<? extends EntityLiving> render) {
            super(render);
            this.render = render;
        }

        private ItemStack lessShield(EntityLivingBase maid, ItemStack stack) {
            return stack == maid.getHeldItemOffhand() && isShield(stack, maid) && standardModel(render) ? ItemStack.EMPTY : stack;
        }

        @Override
        protected ItemStack getRightHandItemStack(EntityLivingBase maid) {
            return lessShield(maid, super.getRightHandItemStack(maid));
        }

        @Override
        protected ItemStack getLeftHandItemStack(EntityLivingBase maid) {
            return lessShield(maid, super.getLeftHandItemStack(maid));
        }

        @Override
        protected void translateAdjustment(EntityLivingBase entity, ItemStack stack, ItemCameraTransforms.TransformType type, EnumHandSide side) {
            if (!(entity instanceof EntityLittleMaid) || stack != entity.getHeldItemMainhand() || !isBrush(stack)) {
                return;
            }
            EntityLittleMaid maid = (EntityLittleMaid) entity;
            if (maid.getSwingStatusDominant().isSwingInProgress) {
                strokes.put(maid, maid.ticksExisted);
            }
            Integer last = strokes.get(maid);
            if (last == null || maid.ticksExisted - last > BRUSHING_TICKS) {
                return;
            }
            // A turn of the wrist back and forth, about the arm, as a brush is used.
            float t = maid.ticksExisted + Minecraft.getMinecraft().getRenderPartialTicks();
            GlStateManager.rotate((float) Math.sin(t * 0.9F) * 30.0F, 0.0F, 0.0F, 1.0F);
        }
    }

    /** Her offhand shield, upright at her side and sized to her. */
    static final class Shield implements LayerRenderer<EntityLivingBase> {
        private final LMRenderMultiModel<? extends EntityLiving> render;

        Shield(LMRenderMultiModel<? extends EntityLiving> render) {
            this.render = render;
        }

        @Override
        public void doRenderLayer(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                float netHeadYaw, float headPitch, float scale) {
            if (!(entity instanceof EntityLittleMaid)) {
                return;
            }
            EntityLittleMaid maid = (EntityLittleMaid) entity;
            ItemStack stack = maid.getHeldItemOffhand();
            if (!isShield(stack, maid) || (maid.isMaidWait() && maid.getMotionId() == null) || !standardModel(render)) {
                return;
            }
            // Her offhand side: her left, unless she is left-handed. Her body's model space: +x her left, +y down, -z front.
            float side = maid.getPrimaryHand() == EnumHandSide.RIGHT ? 1.0F : -1.0F;
            GlStateManager.pushMatrix();
            render.modelMain.bodyPostRender(0.0625F);
            // Just outside her arm, its middle a little above her hand.
            GlStateManager.translate(side * 5.5F * 0.0625F, 6.0F * 0.0625F, -0.5F * 0.0625F);
            if (maid.isSneaking()) {
                GlStateManager.translate(0.0F, 0.0F, 0.02F);
            }
            // Upright (+y up, +z her front), then its face turned out to her side, a little to the front.
            GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(side * 70.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(SHIELD_SCALE, SHIELD_SCALE, SHIELD_SCALE);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableRescaleNormal();
            // The shield's own renderer (its banner pattern too), centred on this point, its face to +z.
            stack.getItem().getTileEntityItemStackRenderer().renderByItem(stack);
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
