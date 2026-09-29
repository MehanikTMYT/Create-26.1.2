package com.simibubi.create.foundation.model;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Which chunk-section layer a whole block model belongs to.
 *
 * <p>Until 26.1 a baked model answered this directly: {@code getRenderTypes(state, random, data)}
 * returned the set of layers the model used, and Create walked {@code chunkBufferLayers()} in
 * reverse and took the first hit - that is, the strictest layer present, with a cutout fallback.
 * The set is gone. 26.1 puts the layer on each quad instead, in
 * {@link BakedQuad.MaterialInfo#layer()}, and a model only reports two aggregate flags
 * ({@code FLAG_TRANSLUCENT}, {@code FLAG_ANIMATED}) which cannot tell solid from cutout.
 *
 * <p>This walks the quads and reproduces the old reduction exactly: the strictest layer any quad
 * uses wins. {@link ChunkSectionLayer} is declared {@code SOLID, CUTOUT, TRANSLUCENT}, which is the
 * same order the reversed chunk-layer scan applied, but the ranking below is written out rather
 * than taken from {@code ordinal()} so that a reordering of the enum cannot silently change it.
 *
 * <p>The seed is the historical {@code 42L}: model variants are chosen at random, and a different
 * seed can select a variant with a different layer.
 */
@OnlyIn(Dist.CLIENT)
public final class BlockModelLayers {

	/** Create's historical variant seed for this query. Changing it changes which variant is measured. */
	public static final long VARIANT_SEED = 42L;

	private BlockModelLayers() {}

	/**
	 * Rank used to reduce several quads to one layer. Higher wins, and the winner is the layer whose
	 * pipeline can draw everything below it: cutout draws opaque geometry correctly because its only
	 * difference from solid is an {@code ALPHA_CUTOUT} shader define, and translucent additionally
	 * blends and sorts.
	 */
	public static int strictness(ChunkSectionLayer layer) {
		return switch (layer) {
			case SOLID -> 0;
			case CUTOUT -> 1;
			case TRANSLUCENT -> 2;
		};
	}

	public static ChunkSectionLayer strictest(ChunkSectionLayer a, ChunkSectionLayer b) {
		return strictness(a) >= strictness(b) ? a : b;
	}

	/**
	 * @return the strictest layer among the given parts' quads, or {@link ChunkSectionLayer#CUTOUT}
	 *         if there are no quads at all - the same fallback the removed lookup used.
	 */
	public static ChunkSectionLayer of(List<BlockStateModelPart> parts) {
		ChunkSectionLayer result = null;
		for (BlockStateModelPart part : parts) {
			for (Direction direction : Direction.values())
				result = reduce(result, part.getQuads(direction));
			result = reduce(result, part.getQuads(null));
		}
		return result == null ? ChunkSectionLayer.CUTOUT : result;
	}

	private static ChunkSectionLayer reduce(ChunkSectionLayer result, List<BakedQuad> quads) {
		for (BakedQuad quad : quads) {
			ChunkSectionLayer layer = quad.materialInfo()
				.layer();
			result = result == null ? layer : strictest(result, layer);
		}
		return result;
	}

	/**
	 * Layer of the model bound to a block state, queried without world context.
	 */
	public static ChunkSectionLayer of(BlockStateModel model) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(VARIANT_SEED), parts);
		return of(parts);
	}

	/**
	 * Layer of the model bound to a block state in the world. Uses the level-aware part collection,
	 * so connected-texture and other data-driven models report the parts they will actually draw.
	 */
	public static ChunkSectionLayer of(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(level, pos, state, RandomSource.create(VARIANT_SEED), parts);
		return of(parts);
	}

	/** Resolves the block state's model from the model manager and reduces it. */
	public static ChunkSectionLayer of(BlockState state) {
		return of(modelOf(state));
	}

	public static BlockStateModel modelOf(BlockState state) {
		return Minecraft.getInstance()
			.getModelManager()
			.getBlockStateModelSet()
			.get(state);
	}

}
