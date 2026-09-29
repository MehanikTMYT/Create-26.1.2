package com.simibubi.create.content.kinetics.gearbox;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public class GearboxRenderer extends KineticBlockEntityRenderer<GearboxBlockEntity, ShaftHalvesRenderState> {

	public GearboxRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ShaftHalvesRenderState createRenderState() {
		return new ShaftHalvesRenderState();
	}

	@Override
	protected void extractSafe(GearboxBlockEntity be, ShaftHalvesRenderState state, float partialTicks,
		Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		state.clearHalves();
		if (state.visualized)
			return;

		final Axis boxAxis = be.getBlockState().getValue(BlockStateProperties.AXIS);
		final BlockPos pos = be.getBlockPos();
		float time = AnimationTime.getRenderTime(be.getLevel());

		for (Direction direction : Iterate.directions) {
			final Axis axis = direction.getAxis();
			if (boxAxis == axis)
				continue;

			float offset = getRotationOffsetForPosition(be, pos, axis);
			float angle = (time * be.getSpeed() * 3f / 10) % 360;

			if (be.getSpeed() != 0 && be.hasSource()) {
				BlockPos source = be.source.subtract(be.getBlockPos());
				Direction sourceFacing =
					Direction.getApproximateNearest(source.getX(), source.getY(), source.getZ());
				if (sourceFacing.getAxis() == direction.getAxis())
					angle *= sourceFacing == direction ? 1 : -1;
				else if (sourceFacing.getAxisDirection() == direction.getAxisDirection())
					angle *= -1;
			}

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
			SuperByteBuffer shaft =
				CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state.blockState, half.direction);
			kineticRotationTransform(shaft, half.direction.getAxis(), half.angle, state.color, state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), shaft);
		}
	}

}
