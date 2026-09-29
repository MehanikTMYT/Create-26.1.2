package com.simibubi.create.content.decoration.copycat;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.foundation.model.BakedQuadHelper;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bars keep their own geometry and borrow only the material's texture, so the quads come from the
 * bars model itself rather than from the material. Ambient occlusion stays off.
 */
public class CopycatBarsModel extends CopycatModel {

	public CopycatBarsModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	protected boolean copycatAmbientOcclusion(BlockStateModelPart original) {
		return false;
	}

	@Override
	protected List<BakedQuad> getCroppedQuads(BlockState state, @Nullable Direction side, RandomSource rand,
		BlockState material, BlockAndTintGetter level, BlockPos pos) {
		List<BakedQuad> superQuads = quadsOf(delegate, state, side, level, pos, rand);
		TextureAtlasSprite targetSprite = particleMaterial(level, pos, material).sprite();

		boolean vertical = state.getValue(CopycatPanelBlock.FACING)
			.getAxis() == Axis.Y;

		if (side != null && (vertical || side.getAxis() == Axis.Y)) {
			for (BakedQuad quad : materialQuads(material, null, level, pos, rand)) {
				if (quad.direction() != Direction.UP)
					continue;
				targetSprite = BakedQuadHelper.getSprite(quad);
				break;
			}
		}

		if (targetSprite == null)
			return superQuads;

		TextureAtlasSprite target = targetSprite;
		List<BakedQuad> quads = new ArrayList<>(superQuads.size());
		for (BakedQuad quad : superQuads) {
			TextureAtlasSprite original = BakedQuadHelper.getSprite(quad);
			quads.add(BakedQuadHelper.mapUv(quad,
				(vertex, u, v) -> BakedQuadHelper.packUv(target.getU(SpriteShiftEntry.getUnInterpolatedU(original, u)),
					target.getV(SpriteShiftEntry.getUnInterpolatedV(original, v)))));
		}

		return quads;
	}

}
