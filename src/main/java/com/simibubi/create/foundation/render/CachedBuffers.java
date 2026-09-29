package com.simibubi.create.foundation.render;

import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperBufferFactory;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.catnip.api.client.render.SuperByteBufferCache.Compartment;
import net.createmod.catnip.api.data.Pair;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create's bridge between Flywheel's {@link PartialModel} and Catnip's cached
 * {@link SuperByteBuffer} pipeline.
 * <p>
 * Catnip 26.1 owns the caching ({@link SuperByteBufferCache}), the buffer construction
 * ({@code SuperBufferFactory.createForBlock(BlockStateModel, BlockState, PoseStack)})
 * and the directional transforms
 * ({@link net.createmod.catnip.api.client.render.CachedBuffers#rotateToFace(Direction)}),
 * but its {@code catnip/common} module carries no Flywheel dependency, so the
 * PartialModel-shaped entry points cannot live there. They live here instead, on the
 * Create side, which depends on both.
 * <p>
 * The BlockState-shaped entry points are delegated to Catnip unchanged so that both
 * families keep sharing one cache instance.
 */
public class CachedBuffers {

	public static final Compartment<PartialModel> PARTIAL = new Compartment<>();
	public static final Compartment<Pair<Direction, PartialModel>> DIRECTIONAL_PARTIAL = new Compartment<>();

	/**
	 * A {@link SuperByteBuffer} that is safe to hand to a <em>deferred</em> draw.
	 *
	 * <p>{@link #partial} returns the instance the cache holds, which is shared by every caller asking
	 * for the same model. That was safe while drawing was immediate: a caller transformed the buffer,
	 * drew it, and {@code renderInto} ended by calling {@code reset()}, so the next caller started
	 * clean.
	 *
	 * <p>26.1 broke that ordering. {@code submitCustomGeometry} stores the draw and runs it later, so
	 * two callers in one frame both transform the shared buffer <em>before</em> either draw happens,
	 * and the second caller's transform wins for both. A contraption carrying two drills is enough to
	 * see it.
	 *
	 * <p>This builds a buffer of its own instead. It costs a tessellation per draw, which is why it is
	 * a separate entry point rather than a change to {@link #partial}: a block-entity renderer drawing
	 * one of a kind can keep using the cache. The cheaper fix belongs in Catnip - a per-draw view over
	 * a cached mesh - and is recorded as such rather than approximated here.
	 */
	public static SuperByteBuffer deferredPartial(PartialModel partial, BlockState referenceState) {
		return SuperBufferFactory.getInstance()
			.createForBlock(partial.get(), referenceState);
	}

	/** @see #deferredPartial */
	public static SuperByteBuffer deferredBlock(BlockState toRender) {
		return SuperBufferFactory.getInstance()
			.createForBlock(toRender);
	}

	public static SuperByteBuffer partial(PartialModel partial, BlockState referenceState) {
		return SuperByteBufferCache.getInstance()
			.get(PARTIAL, partial, () -> SuperBufferFactory.getInstance()
				.createForBlock(partial.get(), referenceState));
	}

	public static SuperByteBuffer partialFacing(PartialModel partial, BlockState referenceState) {
		return partialFacing(partial, referenceState, referenceState.getValue(BlockStateProperties.FACING));
	}

	public static SuperByteBuffer partialFacing(PartialModel partial, BlockState referenceState, Direction facing) {
		return partialDirectional(partial, referenceState, facing,
			net.createmod.catnip.api.client.render.CachedBuffers.rotateToFace(facing));
	}

	public static SuperByteBuffer partialFacingVertical(PartialModel partial, BlockState referenceState,
		Direction facing) {
		return partialDirectional(partial, referenceState, facing,
			net.createmod.catnip.api.client.render.CachedBuffers.rotateToFaceVertical(facing));
	}

	public static SuperByteBuffer partialDirectional(PartialModel partial, BlockState referenceState, Direction dir,
		Supplier<PoseStack> modelTransform) {
		return SuperByteBufferCache.getInstance()
			.get(DIRECTIONAL_PARTIAL, Pair.of(dir, partial), () -> SuperBufferFactory.getInstance()
				.createForBlock(partial.get(), referenceState, modelTransform.get()));
	}

	// --- BlockState family: delegated to Catnip so both families share one cache ---

	public static SuperByteBuffer block(BlockState toRender) {
		return net.createmod.catnip.api.client.render.CachedBuffers.block(toRender);
	}

	public static SuperByteBuffer block(Compartment<BlockState> compartment, BlockState toRender) {
		return net.createmod.catnip.api.client.render.CachedBuffers.block(compartment, toRender);
	}

	public static Supplier<PoseStack> rotateToFace(Direction facing) {
		return net.createmod.catnip.api.client.render.CachedBuffers.rotateToFace(facing);
	}

	public static Supplier<PoseStack> rotateToFaceVertical(Direction facing) {
		return net.createmod.catnip.api.client.render.CachedBuffers.rotateToFaceVertical(facing);
	}
}
