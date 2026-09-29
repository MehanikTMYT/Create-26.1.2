package com.simibubi.create.content.contraptions.bearing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public class BearingRenderer<T extends KineticBlockEntity & IBearingBlockEntity>
	extends KineticBlockEntityRenderer<T, BearingRenderer.State> {

	/**
	 * The bearing's face turns with whatever is attached to it, not with its own shaft, so its angle is
	 * interpolated from the structure rather than taken from the network.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public Direction facing = Direction.UP;
		public PartialModel top;
		public float topAngle;
	}

	public BearingRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(T be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		state.facing = be.getBlockState()
			.getValue(BlockStateProperties.FACING);
		state.top = be.isWoodenTop() ? AllPartialModels.BEARING_TOP_WOODEN : AllPartialModels.BEARING_TOP;

		float interpolatedAngle = be.getInterpolatedAngle(partialTicks - 1);
		state.topAngle = (float) (interpolatedAngle / 180 * Math.PI);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		super.submitSafe(state, ms, collector, camera);

		Direction facing = state.facing;
		SuperByteBuffer superBuffer = CachedBuffers.partial(state.top, state.blockState);
		kineticRotationTransform(superBuffer, facing.getAxis(), state.topAngle, state.color, state.lightCoords);

		if (facing.getAxis()
			.isHorizontal())
			superBuffer.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing.getOpposite())),
				Direction.UP);
		superBuffer.rotateCentered(AngleHelper.rad(-90 - AngleHelper.verticalAngle(facing)), Direction.EAST);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superBuffer);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(State state) {
		BlockState blockState = state.renderedBlockState;
		return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, blockState, blockState
			.getValue(BearingBlock.FACING)
			.getOpposite());
	}

}
