package com.simibubi.create.content.kinetics.simpleRelays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.phys.Vec3;

public class BracketedKineticBlockEntityRenderer
	extends KineticBlockEntityRenderer<BracketedKineticBlockEntity, BracketedKineticBlockEntityRenderer.State> {

	/** A large cog turns its teeth and its shaft by different amounts, so it carries two angles. */
	public static class State extends KineticBlockEntityRenderState {
		public boolean largeCog;
		public Direction facing = Direction.UP;
		public float shaftAngle;
	}

	public BracketedKineticBlockEntityRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(BracketedKineticBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		state.largeCog = AllBlocks.LARGE_COGWHEEL.has(be.getBlockState());
		if (!state.largeCog)
			return;

		state.facing = Direction.fromAxisAndDirection(state.rotationAxis, AxisDirection.POSITIVE);
		state.shaftAngle = getAngleForLargeCogShaft(be, state.rotationAxis);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		if (!state.largeCog) {
			super.submitSafe(state, ms, collector, camera);
			return;
		}

		// Large cogs sometimes have to offset their teeth by 11.25 degrees in order to
		// mesh properly

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			kineticRotationTransform(CachedBuffers.partialFacingVertical(AllPartialModels.SHAFTLESS_LARGE_COGWHEEL,
				state.blockState, state.facing), state, state.lightCoords));

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			kineticRotationTransform(
				CachedBuffers.partialFacingVertical(AllPartialModels.COGWHEEL_SHAFT, state.blockState, state.facing),
				state.rotationAxis, state.shaftAngle, state.color, state.lightCoords));
	}

	public static float getAngleForLargeCogShaft(SimpleKineticBlockEntity be, Axis axis) {
		BlockPos pos = be.getBlockPos();
		float offset = getShaftAngleOffset(axis, pos);
		float time = AnimationTime.getRenderTime(be.getLevel());
		float angle = ((time * be.getSpeed() * 3f / 10 + offset) % 360) / 180 * (float) Math.PI;
		return angle;
	}

	public static float getShaftAngleOffset(Axis axis, BlockPos pos) {
		if (KineticBlockEntityVisual.shouldOffset(axis, pos)) {
			return 22.5f;
		} else {
			return 0;
		}
	}

}
