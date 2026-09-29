package com.simibubi.create.content.trains.observer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.track.TrackOverlayRenderState;
import com.simibubi.create.content.trains.track.TrackOverlayRenderer;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

public class TrackObserverRenderer
	extends SmartBlockEntityRenderer<TrackObserverBlockEntity, TrackObserverRenderer.State> {

	/** Behaviour slots from the smart base, plus the marker on the observed track. */
	public static class State extends SmartBlockEntityRenderState {
		public Vec3i overlayOffset = Vec3i.ZERO;
		public final TrackOverlayRenderState overlay = new TrackOverlayRenderState();
	}

	public TrackObserverRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(TrackObserverBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.overlay.clear();
		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		TrackTargetingBehaviour<TrackObserver> target = be.edgePoint;
		BlockPos targetPosition = target.getGlobalPosition();
		state.overlayOffset = targetPosition.subtract(be.getBlockPos());

		TrackOverlayRenderer.extract(be.getLevel(), targetPosition, target.getTargetDirection(),
			target.getTargetBezier(), RenderedTrackOverlayType.OBSERVER, 1, state.overlay);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.overlay.present)
			return;

		ms.pushPose();
		TransformStack.of(ms)
			.translate(state.overlayOffset);
		TrackOverlayRenderer.submit(state.overlay, ms, collector);
		ms.popPose();
	}

}
