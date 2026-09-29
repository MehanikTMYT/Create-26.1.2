package com.simibubi.create.content.kinetics.belt;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity.CasingType;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.QuadMappingPart;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

/**
 * The belt, plus its casing and cover.
 *
 * <p>The casing type and cover flag still travel from the block entity as {@link ModelData}; what
 * changed is where the model picks them up. There is no {@code getQuads(state, side, rand, data,
 * type)} to receive them any more, so {@code collectParts} asks the level for the data at the
 * position it is already being told about - which is the route NeoForge documents for exactly this.
 */
public class BeltModel extends DelegateBlockStateModel {

	public static final ModelProperty<CasingType> CASING_PROPERTY = new ModelProperty<>();
	public static final ModelProperty<Boolean> COVER_PROPERTY = new ModelProperty<>();

	private static final SpriteShiftEntry SPRITE_SHIFT = AllSpriteShifts.ANDESIDE_BELT_CASING;

	public BeltModel(BlockStateModel template) {
		super(template);
	}

	@Override
	public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
		ModelData data = level.getModelData(pos);
		if (!data.has(CASING_PROPERTY))
			return super.particleMaterial(level, pos, state);
		CasingType type = data.get(CASING_PROPERTY);
		if (type == CasingType.NONE || type == CasingType.BRASS)
			return super.particleMaterial(level, pos, state);
		return new Material.Baked(AllSpriteShifts.ANDESITE_CASING.getOriginal(), false);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		ModelData data = level.getModelData(pos);
		if (!data.has(CASING_PROPERTY)) {
			delegate.collectParts(level, pos, state, random, parts);
			return;
		}

		boolean cover = data.get(COVER_PROPERTY);
		CasingType type = data.get(CASING_PROPERTY);
		boolean brassCasing = type == CasingType.BRASS;

		if (type == CasingType.NONE || brassCasing && !cover) {
			delegate.collectParts(level, pos, state, random, parts);
			return;
		}

		List<BlockStateModelPart> collected = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, collected);

		if (cover) {
			boolean alongX = state.getValue(BeltBlock.HORIZONTAL_FACING)
				.getAxis() == Axis.X;
			BlockStateModel coverModel =
				(brassCasing ? alongX ? AllPartialModels.BRASS_BELT_COVER_X : AllPartialModels.BRASS_BELT_COVER_Z
					: alongX ? AllPartialModels.ANDESITE_BELT_COVER_X : AllPartialModels.ANDESITE_BELT_COVER_Z).get();
			coverModel.collectParts(level, pos, state, random, collected);
		}

		if (brassCasing) {
			parts.addAll(collected);
			return;
		}

		for (BlockStateModelPart part : collected)
			parts.add(QuadMappingPart.of(part, BeltModel::shiftCasing));
	}

	private static BakedQuad shiftCasing(BakedQuad quad) {
		TextureAtlasSprite original = BakedQuadHelper.getSprite(quad);
		if (original != SPRITE_SHIFT.getOriginal())
			return quad;
		return BakedQuadHelper.mapUv(quad,
			(vertex, u, v) -> BakedQuadHelper.packUv(SPRITE_SHIFT.getTargetU(u), SPRITE_SHIFT.getTargetV(v)));
	}

}
