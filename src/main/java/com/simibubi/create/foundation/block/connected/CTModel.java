package com.simibubi.create.foundation.block.connected;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.simibubi.create.content.decoration.copycat.CopycatBlock;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour.CTContext;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.QuadMappingPart;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * Shifts a block's face textures onto the connected-texture variant its neighbours call for.
 *
 * <p>The connection data used to be computed in {@code gatherModelData} and read back in
 * {@code getQuads} through a {@code ModelProperty}, because the two ran at different times and only
 * the first could see the world. 26.1 hands the level, position and state straight to
 * {@code collectParts}, so the round trip had nothing left to carry and the data is computed where it
 * is used. Create's {@code BakedModelWrapperWithData}, which existed only to stage it, is gone with it.
 */
public class CTModel extends DelegateBlockStateModel {

	private final ConnectedTextureBehaviour behaviour;

	public CTModel(BlockStateModel originalModel, ConnectedTextureBehaviour behaviour) {
		super(originalModel);
		this.behaviour = behaviour;
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		List<BlockStateModelPart> original = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, original);

		CTData data = createCTData(level, pos, state);
		for (BlockStateModelPart part : original)
			parts.add(QuadMappingPart.of(part, quad -> shift(quad, data, state, random)));
	}

	protected BakedQuad shift(BakedQuad quad, CTData data, BlockState state, RandomSource random) {
		int index = data.get(quad.direction());
		if (index == -1)
			return quad;

		TextureAtlasSprite sprite = BakedQuadHelper.getSprite(quad);
		CTSpriteShiftEntry spriteShift = behaviour.getShift(state, random, quad.direction(), sprite);
		if (spriteShift == null || sprite != spriteShift.getOriginal())
			return quad;

		return BakedQuadHelper.mapUv(quad, (vertex, u, v) -> BakedQuadHelper
			.packUv(spriteShift.getTargetU(u, index), spriteShift.getTargetV(v, index)));
	}

	protected CTData createCTData(BlockAndTintGetter world, BlockPos pos, BlockState state) {
		CTData data = new CTData();
		MutableBlockPos mutablePos = new MutableBlockPos();
		for (Direction face : Iterate.directions) {
			BlockState actualState = world.getBlockState(pos);
			// shouldRenderFace takes the level and position first now, and the neighbour as a state
			// rather than a position; the occlusion question it answers is unchanged.
			mutablePos.setWithOffset(pos, face);
			if (!behaviour.buildContextForOccludedDirections()
				&& !Block.shouldRenderFace(world, pos, state, world.getBlockState(mutablePos), face)
				&& !(actualState.getBlock() instanceof CopycatBlock ufb
					&& !ufb.canFaceBeOccluded(actualState, face)))
				continue;
			CTType dataType = behaviour.getDataType(world, pos, state, face);
			if (dataType == null)
				continue;
			CTContext context = behaviour.buildContext(world, pos, state, face, dataType.getContextRequirement());
			data.put(face, dataType.getTextureIndex(context));
		}
		return data;
	}

	protected static class CTData {
		private final int[] indices;

		public CTData() {
			indices = new int[6];
			Arrays.fill(indices, -1);
		}

		public void put(Direction face, int texture) {
			indices[face.get3DDataValue()] = texture;
		}

		public int get(Direction face) {
			return indices[face.get3DDataValue()];
		}
	}

}
