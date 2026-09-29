package com.simibubi.create.content.logistics.packagePort.frogport;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class FrogportRenderer extends SmartBlockEntityRenderer<FrogportBlockEntity, FrogportRenderer.State> {

	/**
	 * Where the frog's head, tongue and parcel are in their animation.
	 *
	 * The whole pose depends on the port's target, how far through its throw or catch it is, and whether
	 * a package is in flight - all block entity reads, so the finished angles travel rather than the
	 * inputs to them.
	 */
	public static class State extends SmartBlockEntityRenderState {
		public boolean draw;
		public float yaw;
		public float headPitch;
		public float tonguePitch;
		public float tongueLength;
		public PartialModel headModel;

		public boolean drawPackage;
		public PartialModel rigging;
		public PartialModel box;
		public Vec3 packageOffset = Vec3.ZERO;
		public float packageScale;
		public boolean depositing;
	}

	public FrogportRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FrogportBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.draw = false;
		state.drawPackage = false;

		if (be.addressFilter != null && !be.addressFilter.isBlank())
			extractNameplateOnHover(be, state, Component.literal(be.addressFilter), 1);

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		float yaw = be.getYaw();
		float headPitch = 80;
		float tonguePitch = 0;
		float tongueLength = 0;
		float headPitchModifier = 1;
		boolean hasTarget = be.target != null;
		boolean animating = be.isAnimationInProgress();
		boolean depositing = be.currentlyDepositing;
		Vec3 diff = Vec3.ZERO;

		if (hasTarget) {
			diff = be.target.getExactTargetLocation(be, be.getLevel(), be.getBlockPos())
				.subtract(0, animating && depositing ? 0 : 0.75, 0)
				.subtract(Vec3.atCenterOf(be.getBlockPos()));
			tonguePitch = (float) Mth.atan2(diff.y, diff.multiply(1, 0, 1)
				.length() + (3 / 16f)) * Mth.RAD_TO_DEG;
			tongueLength = Math.max((float) diff.length(), 1);
			headPitch = Mth.clamp(tonguePitch * 2, 60, 100);
		}

		if (animating) {
			float progress = be.animationProgress.getValue(partialTicks);
			float scale;
			float itemDistance;
			if (depositing) {
				double modifier = Math.max(0, 1 - Math.pow((progress - 0.25) * 4 - 1, 4));
				itemDistance =
					(float) Math.max(tongueLength * Math.min(1, (progress - 0.25) * 3), tongueLength * modifier);
				tongueLength *= Math.max(0, 1 - Math.pow((progress * 1.25 - 0.25) * 4 - 1, 4));
				headPitchModifier = (float) Math.max(0, 1 - Math.pow((progress * 1.25) * 2 - 1, 4));
				scale = 0.25f + progress * 3 / 4;
			} else {
				tongueLength *= Math.pow(Math.max(0, 1 - progress * 1.25), 5);
				headPitchModifier = 1 - (float) Math.min(1, Math.max(0, (Math.pow(progress * 1.5, 2) - 0.5) * 2));
				scale = (float) Math.max(0.5, 1 - progress * 1.25);
				itemDistance = tongueLength;
			}
			extractPackage(be, state, diff, scale, itemDistance);
		} else {
			tongueLength = 0;
			float anticipation = be.anticipationProgress.getValue(partialTicks);
			headPitchModifier =
				anticipation > 0 ? (float) Math.max(0, 1 - Math.pow((anticipation * 1.25) * 2 - 1, 4)) : 0;
		}

		headPitch *= headPitchModifier;
		headPitch = Math.max(headPitch, be.manualOpenAnimationProgress.getValue(partialTicks) * 60);
		tongueLength = Math.max(tongueLength, be.manualOpenAnimationProgress.getValue(partialTicks) * 0.25f);

		state.draw = true;
		state.yaw = yaw;
		state.headPitch = headPitch;
		state.tonguePitch = tonguePitch;
		state.tongueLength = tongueLength;
		state.headModel = be.goggles ? AllPartialModels.FROGPORT_HEAD_GOGGLES : AllPartialModels.FROGPORT_HEAD;
	}

	private static void extractPackage(FrogportBlockEntity be, State state, Vec3 diff, float scale,
		float itemDistance) {
		if (be.animatedPackage == null)
			return;
		if (scale < 0.45)
			return;

		Identifier key = BuiltInRegistries.ITEM.getKey(be.animatedPackage.getItem());
		if (key == BuiltInRegistries.ITEM.getDefaultKey())
			return;

		boolean animating = be.isAnimationInProgress();
		boolean depositing = be.currentlyDepositing;

		state.drawPackage = true;
		state.rigging = AllPartialModels.PACKAGE_RIGGING.get(key);
		state.box = AllPartialModels.PACKAGES.get(key);
		state.packageScale = scale;
		state.depositing = depositing;
		state.packageOffset = diff.normalize()
			.scale(itemDistance)
			.subtract(0, animating && depositing ? 0.75 : 0, 0);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.draw)
			return;

		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
			CachedBuffers.partial(AllPartialModels.FROGPORT_BODY, state.blockState)
				.center()
				.rotateYDegrees(state.yaw)
				.uncenter()
				.light(state.lightCoords));

		SuperByteBuffer head = CachedBuffers.partial(state.headModel, state.blockState);
		head.center()
			.rotateYDegrees(state.yaw)
			.uncenter()
			.translate(8 / 16f, 10 / 16f, 11 / 16f)
			.rotateXDegrees(state.headPitch)
			.translateBack(8 / 16f, 10 / 16f, 11 / 16f)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), head);

		SuperByteBuffer tongue = CachedBuffers.partial(AllPartialModels.FROGPORT_TONGUE, state.blockState);
		tongue.center()
			.rotateYDegrees(state.yaw)
			.uncenter()
			.translate(8 / 16f, 10 / 16f, 11 / 16f)
			.rotateXDegrees(state.tonguePitch)
			.scale(1f, 1f, state.tongueLength / (7 / 16f))
			.translateBack(8 / 16f, 10 / 16f, 11 / 16f)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), tongue);

		submitPackage(state, ms, collector);
	}

	private static void submitPackage(State state, PoseStack ms, SubmitNodeCollector collector) {
		if (!state.drawPackage)
			return;

		// The rigging is only shown on the way out; a caught parcel arrives bare.
		PartialModel[] models = state.depositing ? new PartialModel[] { state.box, state.rigging }
			: new PartialModel[] { state.box };

		for (PartialModel model : models) {
			// A fresh buffer per model: drawing one consumes its transforms.
			SuperByteBuffer buf = CachedBuffers.partial(model, state.blockState);
			buf.translate(0, 3 / 16f, 0)
				.translate(state.packageOffset)
				.center()
				.scale(state.packageScale)
				.uncenter()
				.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), buf);
		}
	}

}
