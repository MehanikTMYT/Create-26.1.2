package com.simibubi.create.content.logistics.tableCloth;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.model.BakedQuadHelper;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * A table cloth, with a draped corner added on each side that is not hidden by a neighbour.
 *
 * <p>The corner geometry is a partial model re-textured onto the cloth's own sprite, and is cached
 * per block as it always was - the cache is cleared on reload through {@link #reload()}. The
 * occlusion test moved out of {@code gatherModelData} into {@code collectParts}, which now sees the
 * level; ambient occlusion, which the model used to switch off for itself, is a property of a part
 * in 26.1 and is switched off there.
 */
public class TableClothModel extends DelegateBlockStateModel {

	private static final Map<TableClothBlock, List<List<BakedQuad>>> CORNERS = new HashMap<>();

	public TableClothModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	public static void reload() {
		CORNERS.clear();
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		List<BlockStateModelPart> collected = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, collected);

		EnumSet<Direction> culled = EnumSet.noneOf(Direction.class);
		for (Direction side : Iterate.horizontalDirections)
			if (!Block.shouldRenderFace(level, pos, state, level.getBlockState(pos.relative(side)), side))
				culled.add(side);

		List<List<BakedQuad>> corners = null;
		if (state.getBlock() instanceof TableClothBlock cloth)
			corners = getCorners(cloth, level, pos, state, random);

		for (BlockStateModelPart part : collected)
			parts.add(new ClothPart(part, corners, culled));
	}

	private List<List<BakedQuad>> getCorners(TableClothBlock block, BlockAndTintGetter level, BlockPos pos,
		BlockState state, RandomSource random) {
		List<List<BakedQuad>> cached = CORNERS.get(block);
		if (cached != null)
			return cached;

		TextureAtlasSprite targetSprite = particleMaterial(level, pos, state).sprite();
		List<List<BakedQuad>> list = new ArrayList<>();
		for (PartialModel pm : List.of(AllPartialModels.TABLE_CLOTH_SW, AllPartialModels.TABLE_CLOTH_NW,
			AllPartialModels.TABLE_CLOTH_NE, AllPartialModels.TABLE_CLOTH_SE))
			list.add(getCornerQuads(pm, targetSprite, level, pos, state, random));

		CORNERS.put(block, list);
		return list;
	}

	private static List<BakedQuad> getCornerQuads(PartialModel pm, TextureAtlasSprite targetSprite,
		BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
		List<BlockStateModelPart> cornerParts = new ArrayList<>();
		pm.get()
			.collectParts(level, pos, state, random, cornerParts);

		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : cornerParts)
			for (BakedQuad quad : part.getQuads(null)) {
				TextureAtlasSprite original = BakedQuadHelper.getSprite(quad);
				quads.add(BakedQuadHelper.mapUv(quad, (vertex, u, v) -> BakedQuadHelper.packUv(
					targetSprite.getU(SpriteShiftEntry.getUnInterpolatedU(original, u)),
					targetSprite.getV(SpriteShiftEntry.getUnInterpolatedV(original, v)))));
			}
		return quads;
	}

	/** The cloth's own quads, with a draped corner appended to each visible horizontal face. */
	private record ClothPart(BlockStateModelPart delegate, @Nullable List<List<BakedQuad>> corners,
		EnumSet<Direction> culled) implements BlockStateModelPart {

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			List<BakedQuad> main = delegate.getQuads(direction);
			if (corners == null || direction == null || direction.getAxis() == Axis.Y)
				return main;
			if (culled.contains(direction.getClockWise()))
				return main;

			List<BakedQuad> quads = new ArrayList<>(main);
			quads.addAll(corners.get(direction.get2DDataValue()));
			return quads;
		}

		@Override
		@SuppressWarnings("deprecation")
		public boolean useAmbientOcclusion() {
			return false;
		}

		@Override
		public Material.Baked particleMaterial() {
			return delegate.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return delegate.materialFlags();
		}
	}

}
