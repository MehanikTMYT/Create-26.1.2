package com.simibubi.create.content.fluids.pipes.valve;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FluidValveRenderer
	extends KineticBlockEntityRenderer<FluidValveBlockEntity, FluidValveRenderer.State> {

	/** The pointer's swing, and the quarter-turn correction that depends on how the valve is oriented. */
	public static class State extends KineticBlockEntityRenderState {
		public Direction facing = Direction.UP;
		public float pointerRotation;
		public int pointerRotationOffset;
	}

	public FluidValveRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FluidValveBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		BlockState blockState = be.getBlockState();
		state.facing = blockState.getValue(FluidValveBlock.FACING);
		state.pointerRotation = Mth.lerp(be.pointer.getValue(partialTicks), 0, -90);

		Axis pipeAxis = FluidValveBlock.getPipeAxis(blockState);
		Axis shaftAxis = getRotationAxisOf(be);
		state.pointerRotationOffset =
			pipeAxis.isHorizontal() && shaftAxis == Axis.X || pipeAxis.isVertical() ? 90 : 0;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		super.submitSafe(state, ms, collector, camera);

		SuperByteBuffer pointer = CachedBuffers.partial(AllPartialModels.FLUID_VALVE_POINTER, state.blockState);
		Direction facing = state.facing;
		pointer.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(facing))
			.rotateXDegrees(facing == Direction.UP ? 0 : facing == Direction.DOWN ? 180 : 90)
			.rotateYDegrees(state.pointerRotationOffset + state.pointerRotation)
			.uncenter()
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), pointer);
	}

	@Override
	protected BlockState getRenderedBlockState(FluidValveBlockEntity be) {
		return shaft(getRotationAxisOf(be));
	}

}
