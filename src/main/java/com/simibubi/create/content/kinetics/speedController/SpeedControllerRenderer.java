package com.simibubi.create.content.kinetics.speedController;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SpeedControllerRenderer
	extends SmartBlockEntityRenderer<SpeedControllerBlockEntity, SpeedControllerRenderer.State> {

	/**
	 * A speed controller is a smart block that also spins, so it carries both its behaviour slots and the
	 * rotation the kinetic base would otherwise have worked out.
	 *
	 * The angle still comes from {@link KineticBlockEntityRenderer#getAngleForBe}; only the place it is
	 * stored differs, so there is still one formula in the codebase rather than two.
	 */
	public static class State extends SmartBlockEntityRenderState {
		public boolean spin;
		public BlockState shaftState;
		public Axis rotationAxis = Axis.Y;
		public float angle;
		public Color color = Color.WHITE;

		public boolean hasBracket;
		public boolean alongX;
		public int bracketLight;
	}

	public SpeedControllerRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SpeedControllerBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.spin = !VisualizationManager.supportsVisualization(be.getLevel());
		if (state.spin) {
			state.rotationAxis = KineticBlockEntityRenderer.getRotationAxisOf(be);
			state.shaftState = KineticBlockEntityRenderer.shaft(state.rotationAxis);
			state.angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), state.rotationAxis);
			state.color = KineticBlockEntityRenderer.getKineticColor(be);
		}

		state.hasBracket = be.hasBracket;
		if (!state.hasBracket)
			return;

		BlockPos pos = be.getBlockPos();
		Level world = be.getLevel();
		state.alongX = be.getBlockState()
			.getValue(SpeedControllerBlock.HORIZONTAL_AXIS) == Axis.X;
		state.bracketLight = LevelRenderer.getLightCoords(world, pos.above());
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (state.spin) {
			SuperByteBuffer shaft =
				CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK, state.shaftState);
			KineticBlockEntityRenderer.kineticRotationTransform(shaft, state.rotationAxis, state.angle, state.color,
				state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), shaft);
		}

		if (!state.hasBracket)
			return;

		SuperByteBuffer bracket = CachedBuffers.partial(AllPartialModels.SPEED_CONTROLLER_BRACKET, state.blockState);
		bracket.translate(0, 1, 0);
		bracket.rotateCentered((float) (state.alongX ? Math.PI : Math.PI / 2), Direction.UP);
		bracket.light(state.bracketLight);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), bracket);
	}

}
