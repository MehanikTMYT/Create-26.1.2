package com.simibubi.create.content.redstone.analogLever;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

public class AnalogLeverRenderer extends SafeBlockEntityRenderer<AnalogLeverBlockEntity, AnalogLeverRenderer.State> {

	/**
	 * The lever's position, smoothed across the frame.
	 *
	 * {@code clientState} is an interpolated value that has to be sampled with this frame's partial tick
	 * while the block entity is still readable, so the sample itself is what travels rather than the
	 * inputs to it.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public boolean visualized;
		public float leverState;
	}

	public AnalogLeverRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(AnalogLeverBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.visualized = VisualizationManager.supportsVisualization(be.getLevel());
		if (state.visualized)
			return;

		state.leverState = be.clientState.getValue(partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		BlockState leverState = state.blockState;
		float value = state.leverState;

		// Handle
		SuperByteBuffer handle = CachedBuffers.partial(AllPartialModels.ANALOG_LEVER_HANDLE, leverState);
		float angle = (float) ((value / 15) * 90 / 180 * Math.PI);
		transform(handle, leverState).translate(1 / 2f, 1 / 16f, 1 / 2f)
				.rotate(angle, Direction.EAST)
				.translate(-1 / 2f, -1 / 16f, -1 / 2f);
		handle.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), handle);

		// Indicator
		int color = Color.mixColors(0x2C0300, 0xCD0000, value / 15f);
		SuperByteBuffer indicator =
			transform(CachedBuffers.partial(AllPartialModels.ANALOG_LEVER_INDICATOR, leverState), leverState);
		indicator.light(state.lightCoords)
				.color(color);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), indicator);
	}

	private SuperByteBuffer transform(SuperByteBuffer buffer, BlockState leverState) {
		AttachFace face = leverState.getValue(AnalogLeverBlock.FACE);
		float rX = face == AttachFace.FLOOR ? 0 : face == AttachFace.WALL ? 90 : 180;
		float rY = AngleHelper.horizontalAngle(leverState.getValue(AnalogLeverBlock.FACING));
		buffer.rotateCentered((float) (rY / 180 * Math.PI), Direction.UP);
		buffer.rotateCentered((float) (rX / 180 * Math.PI), Direction.EAST);
		return buffer;
	}

}
