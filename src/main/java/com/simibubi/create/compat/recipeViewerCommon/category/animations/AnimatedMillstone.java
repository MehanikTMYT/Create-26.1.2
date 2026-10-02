package com.simibubi.create.compat.recipeViewerCommon.category.animations;

import com.simibubi.create.foundation.gui.render.GuiScene;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class AnimatedMillstone extends AnimatedKinetics {

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
		GuiScene scene = scene(graphics);
		PoseStack matrixStack = scene.pose();
		matrixStack.pushPose();
		matrixStack.translate(xOffset, yOffset, 0);
		AllGuiTextures.JEI_SHADOW.render(graphics, xOffset + -16, yOffset + 13);
		matrixStack.translate(-2, 18, 0);
		int scale = 22;

		blockElement(scene, AllPartialModels.MILLSTONE_COG)
			.rotateBlock(22.5, getCurrentAngle() * 2, 0)
			.scale(scale)
			.add();

		blockElement(scene, AllBlocks.MILLSTONE.getDefaultState())
			.rotateBlock(22.5, 22.5, 0)
			.scale(scale)
			.add();

		matrixStack.popPose();
		scene.submit();
	}

}
