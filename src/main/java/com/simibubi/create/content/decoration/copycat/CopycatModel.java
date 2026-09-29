package com.simibubi.create.content.decoration.copycat;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.BlockModelLayers;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

/**
 * A block that borrows another block's texture, cropped to its own shape.
 *
 * <p>Four pieces of context used to be staged through {@code ModelData} because {@code getQuads}
 * could not see the world: the material, the per-face occlusion, the material model's own data, and
 * whether the material glows. 26.1 hands the level to {@code collectParts}, so three of them are
 * computed where they are used and the fourth - the material model's data - is simply the filtered
 * level the material model is now collected against.
 *
 * <p>The render-type filter is gone with them. It existed to answer "does the material draw anything
 * in this pass", and 26.1 decides the pass per quad, so there is no pass to be asked about.
 */
public abstract class CopycatModel extends DelegateBlockStateModel {

	/** Still supplied by the block entity, and still the way the material reaches the model. */
	public static final ModelProperty<BlockState> MATERIAL_PROPERTY = new ModelProperty<>();

	/** Vanilla's maximum block light level, the emissivity Create forces onto glowing materials. */
	private static final int MAX_EMISSION = 15;

	public CopycatModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		List<BlockStateModelPart> own = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, own);

		if (!(state.getBlock() instanceof CopycatBlock copycatBlock)) {
			parts.addAll(own);
			return;
		}

		BlockState material = getMaterial(level.getModelData(pos));
		OcclusionData occlusionData = gatherOcclusionData(level, pos, state, material, copycatBlock);
		BlockAndTintGetter filtered = new FilteredBlockAndTintGetter(level,
			targetPos -> copycatBlock.canConnectTexturesToward(level, pos, targetPos, state));
		boolean emissive = material.emissiveRendering(level, pos);

		parts.add(new CopycatPart(own, this, state, copycatBlock, material, filtered, pos, random, occlusionData,
			emissive));
	}

	private OcclusionData gatherOcclusionData(BlockAndTintGetter level, BlockPos pos, BlockState state,
		BlockState material, CopycatBlock copycatBlock) {
		OcclusionData occlusionData = new OcclusionData();
		MutableBlockPos mutablePos = new MutableBlockPos();
		for (Direction face : Iterate.directions) {

			// Rubidium: Run an additional IForgeBlock.hidesNeighborFace check because it
			// seems to be missing in Block.shouldRenderFace
			MutableBlockPos neighbourPos = mutablePos.setWithOffset(pos, face);
			BlockState neighbourState = level.getBlockState(neighbourPos);
			if (state.supportsExternalFaceHiding()
				&& neighbourState.hidesNeighborFace(level, neighbourPos, state, face.getOpposite())) {
				occlusionData.occlude(face);
				continue;
			}

			if (!copycatBlock.canFaceBeOccluded(state, face))
				continue;
			if (!Block.shouldRenderFace(level, pos, material, neighbourState, face))
				occlusionData.occlude(face);
		}
		return occlusionData;
	}

	/**
	 * The material's own quads for one face, collected against the filtered level so that connected
	 * textures see the copycat's neighbourhood rather than the material's.
	 */
	protected static List<BakedQuad> materialQuads(BlockState material, @Nullable Direction side,
		BlockAndTintGetter level, BlockPos pos, RandomSource random) {
		return quadsOf(BlockModelLayers.modelOf(material), material, side, level, pos, random);
	}

	protected static List<BakedQuad> quadsOf(BlockStateModel model, BlockState state, @Nullable Direction side,
		BlockAndTintGetter level, BlockPos pos, RandomSource random) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(level, pos, state, random, parts);
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : parts)
			quads.addAll(part.getQuads(side));
		return quads;
	}

	/**
	 * The returned list must not be mutated.
	 */
	protected abstract List<BakedQuad> getCroppedQuads(BlockState state, @Nullable Direction side, RandomSource rand,
		BlockState material, BlockAndTintGetter level, BlockPos pos);

	public static BlockState getMaterial(ModelData data) {
		BlockState material = data == null ? null : data.get(MATERIAL_PROPERTY);
		return material == null ? AllBlocks.COPYCAT_BASE.getDefaultState() : material;
	}

	/** Whether this model draws its faces without ambient occlusion. Bars do. */
	protected boolean copycatAmbientOcclusion(BlockStateModelPart original) {
		return original.useAmbientOcclusion();
	}

	private record CopycatPart(List<BlockStateModelPart> own, CopycatModel model, BlockState state,
		CopycatBlock copycatBlock, BlockState material, BlockAndTintGetter level, BlockPos pos, RandomSource random,
		OcclusionData occlusionData, boolean emissive) implements BlockStateModelPart {

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			// Rubidium: faces that must always render are emitted from the direction-less bucket
			// below, so that vanilla's culling cannot take them away.
			if (direction != null && copycatBlock.shouldFaceAlwaysRender(state, direction))
				return List.of();

			if (occlusionData.isOccluded(direction))
				return ownQuads(direction);

			List<BakedQuad> quads = model.getCroppedQuads(state, direction, random, material, level, pos);

			if (direction == null) {
				boolean copied = false;
				for (Direction alwaysRender : Iterate.directions)
					if (copycatBlock.shouldFaceAlwaysRender(state, alwaysRender)) {
						if (!copied) {
							quads = new ArrayList<>(quads);
							copied = true;
						}
						quads.addAll(model.getCroppedQuads(state, alwaysRender, random, material, level, pos));
					}
			}

			if (!emissive)
				return quads;

			// Vanilla has one level of emissivity, so this is still all-or-nothing.
			List<BakedQuad> lit = new ArrayList<>(quads.size());
			for (BakedQuad quad : quads)
				lit.add(BakedQuadHelper.withLightEmission(quad, MAX_EMISSION));
			return lit;
		}

		private List<BakedQuad> ownQuads(@Nullable Direction direction) {
			List<BakedQuad> quads = new ArrayList<>();
			for (BlockStateModelPart part : own)
				quads.addAll(part.getQuads(direction));
			return quads;
		}

		@Override
		@SuppressWarnings("deprecation")
		public boolean useAmbientOcclusion() {
			return own.isEmpty() || model.copycatAmbientOcclusion(own.get(0));
		}

		@Override
		public Material.Baked particleMaterial() {
			return BlockModelLayers.modelOf(material)
				.particleMaterial(level, pos, material);
		}

		@Override
		public int materialFlags() {
			return BlockModelLayers.modelOf(material)
				.materialFlags(level, pos, material);
		}
	}

	private static class OcclusionData {
		private final boolean[] occluded;

		public OcclusionData() {
			occluded = new boolean[6];
		}

		public void occlude(Direction face) {
			occluded[face.get3DDataValue()] = true;
		}

		public boolean isOccluded(@Nullable Direction face) {
			return face != null && occluded[face.get3DDataValue()];
		}
	}

}
