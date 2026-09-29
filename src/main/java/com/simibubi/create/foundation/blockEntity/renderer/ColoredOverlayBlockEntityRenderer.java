package com.simibubi.create.foundation.blockEntity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A tinted overlay drawn on top of a block, split across the 26.1.2 extract/submit seam.
 *
 * The split falls naturally here: the colour is a function of block-entity state and so is extracted,
 * while the overlay geometry is looked up from the block state - which the base state already carries -
 * and so can be built during submission. That is why {@link #getOverlayBuffer} now takes the state
 * rather than the block entity: it never needed anything else, and asking it for the block entity would
 * have forced a dependency the new contract does not allow.
 */
public abstract class ColoredOverlayBlockEntityRenderer<T extends BlockEntity, S extends ColoredOverlayBlockEntityRenderer.ColoredOverlayRenderState>
	extends SafeBlockEntityRenderer<T, S> {

	public static class ColoredOverlayRenderState extends CreateBlockEntityRenderState {
		/** True when Flywheel draws this block instead, in which case the renderer stays out of the way. */
		public boolean visualized;
		public int color;
	}

	public ColoredOverlayBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	protected void extractSafe(T be, S state, float partialTicks, Vec3 cameraPosition) {
		state.visualized = VisualizationManager.supportsVisualization(be.getLevel());
		if (state.visualized)
			return;
		state.color = getColor(be, partialTicks);
	}

	@Override
	protected void submitSafe(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;
		SuperByteBuffer overlay = tint(getOverlayBuffer(state), state.color, state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), overlay);
	}

	/** Read from the block entity while it is still reachable. */
	protected abstract int getColor(T be, float partialTicks);

	/** Built from the extracted state; the block entity is gone by the time this runs. */
	protected abstract SuperByteBuffer getOverlayBuffer(S state);

	public static SuperByteBuffer tint(SuperByteBuffer buffer, int color, int light) {
		return buffer.color(color)
			.light(light);
	}
}
