package com.simibubi.create.content.trains.signal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.OverlayState;
import com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState;
import com.simibubi.create.content.trains.track.TrackOverlayRenderState;
import com.simibubi.create.content.trains.track.TrackOverlayRenderer;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

public class SignalRenderer extends SafeBlockEntityRenderer<SignalBlockEntity, SignalRenderer.State> {

	/** The lamp, lit or unlit, plus the marker sitting on the track this signal guards. */
	public static class State extends CreateBlockEntityRenderState {
		public boolean drawLamp;
		public PartialModel lamp;
		public int lampLight;
		public Vec3i overlayOffset = Vec3i.ZERO;
		public final TrackOverlayRenderState overlay = new TrackOverlayRenderState();
	}

	public SignalRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SignalBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.drawLamp = false;
		state.overlay.clear();

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		SignalState signalState = be.getState();
		OverlayState overlayState = be.getOverlay();

		// A red lamp is drawn at full block light rather than the light where it stands, so the lit and
		// unlit cases carry different light values as well as different models.
		float renderTime = AnimationTime.getRenderTime(be.getLevel());
		state.drawLamp = true;
		if (signalState.isRedLight(renderTime)) {
			state.lamp = AllPartialModels.SIGNAL_ON;
			state.lampLight = LightCoordsUtil.pack(15, 0);
		} else {
			state.lamp = AllPartialModels.SIGNAL_OFF;
			state.lampLight = state.lightCoords;
		}

		if (overlayState == OverlayState.SKIP)
			return;

		TrackTargetingBehaviour<SignalBoundary> target = be.edgePoint;
		BlockPos targetPosition = target.getGlobalPosition();
		RenderedTrackOverlayType type =
			overlayState == OverlayState.DUAL ? RenderedTrackOverlayType.DUAL_SIGNAL : RenderedTrackOverlayType.SIGNAL;

		state.overlayOffset = targetPosition.subtract(be.getBlockPos());
		TrackOverlayRenderer.extract(be.getLevel(), targetPosition, target.getTargetDirection(),
			target.getTargetBezier(), type, 1, state.overlay);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.drawLamp)
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
				CachedBuffers.partial(state.lamp, state.blockState)
					.light(state.lampLight));

		if (!state.overlay.present)
			return;

		ms.pushPose();
		TransformStack.of(ms)
			.translate(state.overlayOffset);
		TrackOverlayRenderer.submit(state.overlay, ms, collector);
		ms.popPose();
	}

}
