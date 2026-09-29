package com.simibubi.create.content.decoration.girder;

import java.util.List;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.block.connected.CTModel;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Adds a bracket to each side of a girder that continues into a neighbour.
 *
 * <p>The connection test used to run in {@code gatherModelData} and its result travelled to
 * {@code getQuads} through a {@code ModelProperty}. Both now happen in one place, and the brackets
 * are contributed as extra model parts rather than as extra quads appended to the girder's own:
 * a partial model is a {@link BlockStateModel} in 26.1 and hands out parts of its own.
 */
public class ConnectedGirderModel extends CTModel {

	public ConnectedGirderModel(BlockStateModel originalModel) {
		super(originalModel, new GirderCTBehaviour());
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		super.collectParts(level, pos, state, random, parts);

		for (Direction d : Iterate.horizontalDirections)
			if (GirderBlock.isConnected(level, pos, state, d))
				AllPartialModels.METAL_GIRDER_BRACKETS.get(d)
					.get()
					.collectParts(level, pos, state, random, parts);
	}

}
