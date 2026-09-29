package com.simibubi.create.content.kinetics.crank;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public class HandCrankRenderer extends KineticBlockEntityRenderer<HandCrankBlockEntity, HandCrankRenderer.State> {

	/**
	 * The handle turns on its own, at its own angle, whether or not the shaft below it does.
	 *
	 * The handle model is carried as a supplier rather than a buffer: a {@code SuperByteBuffer} is
	 * transformed in place as it is drawn, so one must not outlive the frame that draws it.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public boolean renderShaft;
		public Supplier<SuperByteBuffer> handle;
		public Direction.Axis handleAxis = Direction.Axis.Y;
		public float handleAngle;
	}

	public HandCrankRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(HandCrankBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		state.renderShaft = be.shouldRenderShaft();
		if (state.visualized)
			return;

		state.handle = be.getRenderedHandle();
		state.handleAxis = be.getBlockState()
			.getValue(FACING)
			.getAxis();
		state.handleAngle = AngleHelper.rad(be.getIndependentAngle(partialTicks));
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.renderShaft)
			super.submitSafe(state, ms, collector, camera);

		if (state.visualized || state.handle == null)
			return;

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			kineticRotationTransform(state.handle.get(), state.handleAxis, state.handleAngle, state.color,
				state.lightCoords));
	}

}
