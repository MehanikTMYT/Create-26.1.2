package com.simibubi.create.content.kinetics.flywheel;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FlywheelRenderer extends KineticBlockEntityRenderer<FlywheelBlockEntity, FlywheelRenderer.State> {

	/** The wheel spins at its own visual speed, which lags the network's for weight. */
	public static class State extends KineticBlockEntityRenderState {
		public float wheelAngle;
	}

	public FlywheelRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FlywheelBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		float speed = be.visualSpeed.getValue(partialTicks) * 3 / 10f;
		state.wheelAngle = AngleHelper.rad(be.angle + speed * partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (state.visualized)
			return;

		SuperByteBuffer wheel = CachedBuffers.block(state.blockState);
		kineticRotationTransform(wheel, state.rotationAxis, state.wheelAngle, state.color, state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), wheel);
	}

	@Override
	protected BlockState getRenderedBlockState(FlywheelBlockEntity be) {
		return shaft(getRotationAxisOf(be));
	}

}
