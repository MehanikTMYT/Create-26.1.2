package com.simibubi.create.content.trains.track;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.level.wrapper.SchematicLevel;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws track targeting markers, on the client and nowhere else.
 *
 * This used to be a {@code @OnlyIn(Dist.CLIENT)} method hanging off {@link TrackTargetingBehaviour},
 * which is a gameplay behaviour: it reads and writes NBT, ticks, and owns edge points on both sides.
 * Carrying a renderer there meant the behaviour dragged {@code MultiBufferSource}, {@code RenderType}
 * and the buffer cache along with it. The drawing moved here instead, and the behaviour keeps only the
 * data.
 *
 * Two pipelines consume it. Block-entity renderers extract once and submit later; the hover preview in
 * {@link TrackTargetingClient} runs inside a level-render pass that still has a real buffer source of
 * its own, and draws immediately. Both share the same extraction, so they cannot drift apart.
 */
public class TrackOverlayRenderer {

	/**
	 * Works out which marker to draw and where.
	 *
	 * Returns quietly with {@code present == false} for anything that should not draw at all - a
	 * schematic preview, a block that is not track any more, or a track block with no marker for this
	 * overlay type - which is exactly what the old early-outs did.
	 */
	public static void extract(LevelAccessor level, BlockPos pos, AxisDirection direction,
		BezierTrackPointLocation bezier, RenderedTrackOverlayType type, float scale,
		TrackOverlayRenderState out) {

		out.clear();

		if (level instanceof SchematicLevel && !(level instanceof PonderLevel))
			return;

		BlockState trackState = level.getBlockState(pos);
		Block block = trackState.getBlock();
		if (!(block instanceof ITrackBlock track))
			return;

		// prepareTrackOverlay both picks the model and places it, so it is run against a stack that
		// starts at identity and the local matrix it leaves behind is what travels.
		PoseStack scratch = new PoseStack();
		PartialModel partial =
			track.prepareTrackOverlay(TransformStack.of(scratch), level, pos, trackState, bezier, direction, type);
		if (partial == null)
			return;

		out.present = true;
		out.partial = partial;
		out.trackState = trackState;
		out.transform.set(scratch.last()
			.pose());
		out.light = LevelRenderer.getLightCoords(level, pos);
		out.scale = scale;
	}

	/** The block-entity path: hand the marker to the frame's collector. */
	public static void submit(TrackOverlayRenderState state, PoseStack ms, SubmitNodeCollector collector) {
		if (!state.present)
			return;

		ms.pushPose();
		ms.mulPose(state.transform);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), buffer(state));
		ms.popPose();
	}

	/** The hover-preview path, which draws inside a level-render pass with its own buffer source. */
	public static void renderImmediate(TrackOverlayRenderState state, PoseStack ms, MultiBufferSource buffer) {
		if (!state.present)
			return;

		ms.pushPose();
		ms.mulPose(state.transform);
		buffer(state).renderInto(ms, buffer.getBuffer(RenderTypes.cutoutMovingBlock()));
		ms.popPose();
	}

	/** A fresh buffer each time: drawing one consumes its transforms. */
	private static SuperByteBuffer buffer(TrackOverlayRenderState state) {
		return CachedBuffers.partial(state.partial, state.trackState)
			.translate(.5, 0, .5)
			.scale(state.scale)
			.translate(-.5, 0, -.5)
			.light(state.light);
	}

}
