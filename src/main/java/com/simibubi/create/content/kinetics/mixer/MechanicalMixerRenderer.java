package com.simibubi.create.content.kinetics.mixer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public class MechanicalMixerRenderer
	extends KineticBlockEntityRenderer<MechanicalMixerBlockEntity, MechanicalMixerRenderer.State> {

	/** The head travels down and spins at a speed of its own, independent of the cogwheel above it. */
	public static class State extends KineticBlockEntityRenderState {
		public float headOffset;
		public float headAngle;
	}

	public MechanicalMixerRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(MechanicalMixerBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		state.headOffset = be.getRenderedHeadOffset(partialTicks);
		float speed = be.getRenderedHeadRotationSpeed(partialTicks);
		float time = AnimationTime.getRenderTime(be.getLevel());
		state.headAngle = ((time * speed * 6 / 10f) % 360) / 180 * (float) Math.PI;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		SuperByteBuffer superBuffer = CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, state.blockState);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			kineticRotationTransform(superBuffer, state, state.lightCoords));

		SuperByteBuffer poleRender = CachedBuffers.partial(AllPartialModels.MECHANICAL_MIXER_POLE, state.blockState);
		poleRender.translate(0, -state.headOffset, 0)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), poleRender);

		SuperByteBuffer headRender = CachedBuffers.partial(AllPartialModels.MECHANICAL_MIXER_HEAD, state.blockState);
		headRender.rotateCentered(state.headAngle, Direction.UP)
			.translate(0, -state.headOffset, 0)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), headRender);
	}

}
