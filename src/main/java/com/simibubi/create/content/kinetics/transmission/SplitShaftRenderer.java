package com.simibubi.create.content.kinetics.transmission;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.ShaftHalvesRenderState;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public class SplitShaftRenderer extends KineticBlockEntityRenderer<SplitShaftBlockEntity, ShaftHalvesRenderState> {

	public SplitShaftRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ShaftHalvesRenderState createRenderState() {
		return new ShaftHalvesRenderState();
	}

	@Override
	protected void extractSafe(SplitShaftBlockEntity be, ShaftHalvesRenderState state, float partialTicks,
		Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		state.clearHalves();
		if (state.visualized)
			return;

		Block block = be.getBlockState().getBlock();
		final Axis boxAxis = ((IRotate) block).getRotationAxis(be.getBlockState());
		final BlockPos pos = be.getBlockPos();
		float time = AnimationTime.getRenderTime(be.getLevel());

		for (Direction direction : Iterate.directions) {
			Axis axis = direction.getAxis();
			if (boxAxis != axis)
				continue;

			float offset = getRotationOffsetForPosition(be, pos, axis);
			float angle = (time * be.getSpeed() * 3f / 10) % 360;
			float modifier = be.getRotationSpeedModifier(direction);

			angle *= modifier;
			angle += offset;
			angle = angle / 180f * (float) Math.PI;

			ShaftHalvesRenderState.Half half = state.nextHalf();
			half.direction = direction;
			half.angle = angle;
		}
	}

	@Override
	protected void submitSafe(ShaftHalvesRenderState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {
		if (state.visualized)
			return;

		for (ShaftHalvesRenderState.Half half : state.activeHalves()) {
			SuperByteBuffer superByteBuffer =
				CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state.blockState, half.direction);
			kineticRotationTransform(superByteBuffer, half.direction.getAxis(), half.angle, state.color,
				state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superByteBuffer);
		}
	}

}
