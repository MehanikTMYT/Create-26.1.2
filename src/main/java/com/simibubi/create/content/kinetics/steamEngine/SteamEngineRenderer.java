package com.simibubi.create.content.kinetics.steamEngine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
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

public class SteamEngineRenderer
	extends SafeBlockEntityRenderer<SteamEngineBlockEntity, SteamEngineRenderer.State> {

	/**
	 * Where the piston sits on its stroke, and the two angles that follow from it.
	 *
	 * The stroke comes from the shaft the engine drives, which is a second block entity, so all three
	 * numbers are worked out while both are still in reach.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public boolean draw;
		public Direction facing = Direction.UP;
		public boolean roll90;
		public float piston;
		public float linkageAngle;
		public float connectorAngle;
	}

	public SteamEngineRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SteamEngineBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.draw = false;

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		Float angle = be.getTargetAngle();
		if (angle == null)
			return;

		BlockState blockState = be.getBlockState();
		Direction facing = SteamEngineBlock.getFacing(blockState);
		Axis facingAxis = facing.getAxis();
		Axis axis = Axis.Y;

		PoweredShaftBlockEntity shaft = be.getShaft();
		if (shaft != null)
			axis = KineticBlockEntityRenderer.getRotationAxisOf(shaft);

		boolean roll90 = facingAxis.isHorizontal() && axis == Axis.Y || facingAxis.isVertical() && axis == Axis.Z;

		float piston = ((6 / 16f) * Mth.sin(angle)
			- Mth.sqrt(Mth.square(14 / 16f) - Mth.square(6 / 16f) * Mth.square(Mth.cos(angle))));
		float distance = Mth.sqrt(Mth.square(piston - 6 / 16f * Mth.sin(angle)));
		float angle2 = (float) Math.acos(distance / (14 / 16f)) * (Mth.cos(angle) >= 0 ? 1f : -1f);

		state.draw = true;
		state.facing = facing;
		state.roll90 = roll90;
		state.piston = piston;
		state.linkageAngle = angle2;
		state.connectorAngle = -(angle + Mth.HALF_PI);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		BlockState blockState = state.blockState;
		Direction facing = state.facing;
		boolean roll90 = state.roll90;
		int light = state.lightCoords;

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			transformed(AllPartialModels.ENGINE_PISTON, blockState, facing, roll90)
				.translate(0, state.piston + 20 / 16f, 0)
				.light(light));

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			transformed(AllPartialModels.ENGINE_LINKAGE, blockState, facing, roll90)
				.center()
				.translate(0, 1, 0)
				.uncenter()
				.translate(0, state.piston + 20 / 16f, 0)
				.translate(0, 4 / 16f, 8 / 16f)
				.rotateX(state.linkageAngle)
				.translate(0, -4 / 16f, -8 / 16f)
				.light(light));

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			transformed(AllPartialModels.ENGINE_CONNECTOR, blockState, facing, roll90)
				.translate(0, 2, 0)
				.center()
				.rotateX(state.connectorAngle)
				.uncenter()
				.light(light));
	}

	private SuperByteBuffer transformed(PartialModel model, BlockState blockState, Direction facing, boolean roll90) {
		return CachedBuffers.partial(model, blockState)
			.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(facing))
			.rotateXDegrees(AngleHelper.verticalAngle(facing) + 90)
			.rotateYDegrees(roll90 ? -90 : 0)
			.uncenter();
	}

	@Override
	public int getViewDistance() {
		return 128;
	}

}
