package com.simibubi.create.compat.recipeViewerCommon.category.animations;

import com.simibubi.create.foundation.gui.render.GuiScene;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public class AnimatedCrushingWheels extends AnimatedKinetics {

	private final BlockState wheel = AllBlocks.CRUSHING_WHEEL.getDefaultState()
			.setValue(BlockStateProperties.AXIS, Direction.Axis.X);

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
		GuiScene scene = scene(graphics);
		PoseStack matrixStack = scene.pose();
		matrixStack.pushPose();
		matrixStack.translate(xOffset, yOffset, 0);
		matrixStack.mulPose(Axis.YP.rotationDegrees(-22.5f));
		int scale = 22;

		blockElement(scene, wheel)
				.rotateBlock(0, 90, -getCurrentAngle())
				.scale(scale)
				.add();

		blockElement(scene, wheel)
				.rotateBlock(0, 90, getCurrentAngle())
				.atLocal(2, 0, 0)
				.scale(scale)
				.add();

		matrixStack.popPose();
		scene.submit();
	}

}
