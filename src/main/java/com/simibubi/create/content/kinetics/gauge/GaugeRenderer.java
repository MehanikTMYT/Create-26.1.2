package com.simibubi.create.content.kinetics.gauge;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.content.kinetics.gauge.GaugeBlock.Type;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class GaugeRenderer extends ShaftRenderer<GaugeBlockEntity, GaugeRenderer.State> {

	/**
	 * Which faces of the gauge show a head, and how far its needle has swung.
	 *
	 * Whether a face shows a head depends on its neighbours, so the set is decided while the level is
	 * readable rather than in the middle of the draw.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public boolean draw;
		public float progress;
		public final List<Direction> faces = new ArrayList<>();
	}

	protected GaugeBlock.Type type;

	public static GaugeRenderer speed(BlockEntityRendererProvider.Context context) {
		return new GaugeRenderer(context, Type.SPEED);
	}

	public static GaugeRenderer stress(BlockEntityRendererProvider.Context context) {
		return new GaugeRenderer(context, Type.STRESS);
	}

	protected GaugeRenderer(BlockEntityRendererProvider.Context context, GaugeBlock.Type type) {
		super(context);
		this.type = type;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(GaugeBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.faces.clear();
		state.draw = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.draw)
			return;

		BlockState gaugeState = be.getBlockState();
		state.progress = Mth.lerp(partialTicks, be.prevDialState, be.dialState);

		for (Direction facing : Iterate.directions)
			if (((GaugeBlock) gaugeState.getBlock()).shouldRenderHeadOnFace(be.getLevel(), be.getBlockPos(), gaugeState,
				facing))
				state.faces.add(facing);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		super.submitSafe(state, ms, collector, camera);

		PartialModel partialModel =
			type == Type.SPEED ? AllPartialModels.GAUGE_HEAD_SPEED : AllPartialModels.GAUGE_HEAD_STRESS;
		float dialPivot = 5.75f / 16;

		for (Direction facing : state.faces) {
			// A buffer is spent by the draw that consumes it, so each face cuts its own pair.
			SuperByteBuffer dialBuffer = CachedBuffers.partial(AllPartialModels.GAUGE_DIAL, state.blockState);
			rotateBufferTowards(dialBuffer, facing).translate(0, dialPivot, dialPivot)
				.rotate((float) (Math.PI / 2 * -state.progress), Direction.EAST)
				.translate(0, -dialPivot, -dialPivot)
				.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), dialBuffer);

			SuperByteBuffer headBuffer = CachedBuffers.partial(partialModel, state.blockState);
			rotateBufferTowards(headBuffer, facing).light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), headBuffer);
		}
	}

	protected SuperByteBuffer rotateBufferTowards(SuperByteBuffer buffer, Direction target) {
		return buffer.rotateCentered((float) ((-target.toYRot() - 90) / 180 * Math.PI), Direction.UP);
	}

}
