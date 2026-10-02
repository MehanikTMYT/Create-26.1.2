package com.simibubi.create.compat.recipeViewerCommon.category.animations;

import com.simibubi.create.foundation.gui.render.GuiScene;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;

import net.createmod.catnip.api.client.gui.UIRenderHelper;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import net.neoforged.neoforge.fluids.FluidStack;

public class AnimatedItemDrain extends AnimatedKinetics {

	private FluidStack fluid;

	public AnimatedItemDrain withFluid(FluidStack fluid) {
		this.fluid = fluid;
		return this;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
		GuiScene scene = scene(graphics);
		PoseStack matrixStack = scene.pose();
		matrixStack.pushPose();
		matrixStack.translate(xOffset, yOffset, 0);
		matrixStack.mulPose(Axis.XP.rotationDegrees(-15.5f));
		matrixStack.mulPose(Axis.YP.rotationDegrees(22.5f));
		int scale = 20;

		blockElement(scene, AllBlocks.ITEM_DRAIN.getDefaultState())
			.scale(scale)
			.add();

		matrixStack.scale(1, -1, 1);
		matrixStack.scale(scale, scale, scale);
		float from = 2 / 16f;
		float to = 1f - from;
		scene.draw((ms, buffers) -> FluidRenderHelper.renderFluidBox(fluid, from, from, from, to, 3 / 4f, to, buffers, ms,
			LightCoordsUtil.FULL_BRIGHT, false, true));

		matrixStack.popPose();
		scene.submit();
	}
}
