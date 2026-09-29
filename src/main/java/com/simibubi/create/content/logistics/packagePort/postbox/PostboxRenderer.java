package com.simibubi.create.content.logistics.packagePort.postbox;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.transform.Transform;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class PostboxRenderer extends SmartBlockEntityRenderer<PostboxBlockEntity, PostboxRenderer.State> {

	/** Which way the box faces and how far its flag has swung. */
	public static class State extends SmartBlockEntityRenderState {
		public float yRot;
		public float flagProgress;
	}

	public PostboxRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(PostboxBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		if (be.addressFilter != null && !be.addressFilter.isBlank())
			extractNameplateOnHover(be, state, Component.literal(be.addressFilter), 1);

		state.yRot = Mth.DEG_TO_RAD * (180 - be.getBlockState()
			.getValue(PostboxBlock.FACING)
			.toYRot());
		state.flagProgress = flagProgress(be, partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		SuperByteBuffer sbb = CachedBuffers.partial(AllPartialModels.POSTBOX_FLAG, state.blockState);
		sbb.light(state.lightCoords)
			.rotateCentered(state.yRot, Axis.YP);
		transformFlag(sbb, state.flagProgress);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), sbb);
	}

	/**
	 * How far the flag has swung, including the little overshoot it does when it settles.
	 *
	 * Shared by the overloads below: the motion is the same whichever object is being transformed, and
	 * only the transform calls differ - SuperByteBuffer stopped being a Flywheel Transform in 26.1, so
	 * there is no longer one type that covers both callers.
	 */
	public static float flagProgress(PostboxBlockEntity be, float partialTicks) {
		float value = be.flag.getValue(partialTicks);
		float progress = (float) (Math.pow(Math.min(value * 5, 1), 2));
		if (be.flag.getChaseTarget() > 0 && !be.flag.settled() && progress == 1) {
			float wiggleProgress = (value - .2f) / .8f;
			progress += (Math.sin(wiggleProgress * (2 * Mth.PI) * 4) / 8f) / Math.max(1, 8f * wiggleProgress);
		}
		return progress;
	}

	public static void transformFlag(Transform<?> flag, PostboxBlockEntity be, float partialTicks) {
		transformFlag(flag, flagProgress(be, partialTicks));
	}

	public static void transformFlag(Transform<?> flag, float progress) {
		flag.translate(0, 10 / 16f, 2 / 16f);
		flag.rotateXDegrees(-progress * 90);
		flag.translateBack(0, 10 / 16f, 2 / 16f);
	}

	public static void transformFlag(SuperByteBuffer flag, float progress) {
		flag.translate(0, 10 / 16f, 2 / 16f);
		flag.rotateXDegrees(-progress * 90);
		flag.translateBack(0, 10 / 16f, 2 / 16f);
	}

}
