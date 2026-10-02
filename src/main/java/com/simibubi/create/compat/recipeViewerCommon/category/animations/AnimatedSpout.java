package com.simibubi.create.compat.recipeViewerCommon.category.animations;

import com.simibubi.create.foundation.gui.render.GuiScene;
import java.util.List;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.gui.UIRenderHelper;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

import net.neoforged.neoforge.fluids.FluidStack;

public class AnimatedSpout extends AnimatedKinetics {

	private List<FluidStack> fluids;

	public AnimatedSpout withFluids(List<FluidStack> fluids) {
		this.fluids = fluids;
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

		blockElement(scene, AllBlocks.SPOUT.getDefaultState())
			.scale(scale)
			.add();

		float cycle = (AnimationTickHolder.getRenderTime() - offset * 8) % 30;
		float squeeze = cycle < 20 ? Mth.sin((float) (cycle / 20f * Math.PI)) : 0;
		squeeze *= 20;

		matrixStack.pushPose();

		blockElement(scene, AllPartialModels.SPOUT_TOP)
			.scale(scale)
			.add();
		matrixStack.translate(0, -3 * squeeze / 32f, 0);
		blockElement(scene, AllPartialModels.SPOUT_MIDDLE)
			.scale(scale)
			.add();
		matrixStack.translate(0, -3 * squeeze / 32f, 0);
		blockElement(scene, AllPartialModels.SPOUT_BOTTOM)
			.scale(scale)
			.add();
		matrixStack.translate(0, -3 * squeeze / 32f, 0);

		matrixStack.popPose();

		blockElement(scene, AllBlocks.DEPOT.getDefaultState())
			.atLocal(0, 2, 0)
			.scale(scale)
			.add();

		matrixStack.pushPose();
		matrixStack.scale(1, -1, 1);
		matrixStack.scale(16, 16, 16);
		float from = 3f / 16f;
		float to = 17f / 16f;
		FluidStack fluidStack = fluids.get(0);
		scene.draw((ms, buffers) -> FluidRenderHelper.renderFluidBox(fluidStack, from, from, from, to, to, to, buffers, ms,
			LightCoordsUtil.FULL_BRIGHT, false, true));
		matrixStack.popPose();

		float width = 1 / 128f * squeeze;
		matrixStack.translate(scale / 2f, scale * 1.5f, scale / 2f);
		matrixStack.scale(1, -1, 1);
		matrixStack.scale(16, 16, 16);
		matrixStack.translate(-0.5f, 0, -0.5f);
		float streamFrom = -width / 2 + 0.5f;
		float streamTo = width / 2 + 0.5f;
		scene.draw((ms, buffers) -> FluidRenderHelper.renderFluidBox(fluidStack, streamFrom, 0, streamFrom, streamTo, 2, streamTo,
			buffers, ms, LightCoordsUtil.FULL_BRIGHT, false, true));

		matrixStack.popPose();
		scene.submit();
	}

}
