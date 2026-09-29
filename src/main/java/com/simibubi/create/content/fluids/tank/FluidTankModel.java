package com.simibubi.create.content.fluids.tank;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hides the walls between tanks that have merged into one multiblock.
 *
 * <p>The tank decides for itself which faces to drop, so the quads it keeps must survive vanilla's
 * own face culling: they are moved into the direction-less bucket, exactly as the pre-26.1 override
 * did by answering {@code getQuads(side != null)} with an empty list and returning everything for
 * {@code side == null}. What changed is only that a model says this through its parts now.
 */
public class FluidTankModel extends CTModel {

	public static FluidTankModel standard(BlockStateModel originalModel) {
		return new FluidTankModel(originalModel, AllSpriteShifts.FLUID_TANK, AllSpriteShifts.FLUID_TANK_TOP,
			AllSpriteShifts.FLUID_TANK_INNER);
	}

	public static FluidTankModel creative(BlockStateModel originalModel) {
		return new FluidTankModel(originalModel, AllSpriteShifts.CREATIVE_FLUID_TANK, AllSpriteShifts.CREATIVE_CASING,
			AllSpriteShifts.CREATIVE_CASING);
	}

	private FluidTankModel(BlockStateModel originalModel, CTSpriteShiftEntry side, CTSpriteShiftEntry top,
		CTSpriteShiftEntry inner) {
		super(originalModel, new FluidTankCTBehaviour(side, top, inner));
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		List<BlockStateModelPart> connected = new ArrayList<>();
		super.collectParts(level, pos, state, random, connected);

		boolean[] culled = new boolean[Direction.values().length];
		for (Direction d : Iterate.horizontalDirections)
			culled[d.get3DDataValue()] = ConnectivityHandler.isConnected(level, pos, pos.relative(d));

		for (BlockStateModelPart part : connected)
			parts.add(new UncullableTankPart(part, culled));
	}

	/**
	 * Every quad the tank still wants, reported as direction-less so vanilla does not cull it again.
	 */
	private record UncullableTankPart(BlockStateModelPart delegate, List<BakedQuad> quads)
		implements BlockStateModelPart {

		UncullableTankPart(BlockStateModelPart delegate, boolean[] culled) {
			this(delegate, collect(delegate, culled));
		}

		private static List<BakedQuad> collect(BlockStateModelPart delegate, boolean[] culled) {
			List<BakedQuad> quads = new ArrayList<>();
			for (Direction d : Iterate.directions)
				if (!culled[d.get3DDataValue()])
					quads.addAll(delegate.getQuads(d));
			quads.addAll(delegate.getQuads(null));
			return quads;
		}

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			return direction == null ? quads : List.of();
		}

		@Override
		@SuppressWarnings("deprecation")
		public boolean useAmbientOcclusion() {
			return delegate.useAmbientOcclusion();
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
