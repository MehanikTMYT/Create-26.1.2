package com.simibubi.create.content.kinetics.simpleRelays;

import java.util.List;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.model.BlockModelLayers;

import net.createmod.catnip.impl.neoforge.render.VirtualRenderHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;

/**
 * Draws only the bracket around a shaft, never the shaft itself - the shaft is drawn by its
 * block-entity renderer because it spins. Ponder's virtual rendering is the exception: there the
 * template model is what should appear.
 *
 * <p>The bracket used to be resolved in {@code getModelData} and read back in {@code getQuads}. Both
 * now happen in {@code collectParts}, which is handed the level.
 * The virtual marker itself moved from Ponder to Catnip in 26.1; it is the same ModelProperty flag.
 */
public class BracketedKineticBlockModel extends DelegateBlockStateModel {

	public BracketedKineticBlockModel(BlockStateModel template) {
		super(template);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		ModelData blockEntityData = level.getModelData(pos);
		if (VirtualRenderHelper.isVirtual(blockEntityData)) {
			delegate.collectParts(level, pos, state, random, parts);
			return;
		}

		BracketedBlockEntityBehaviour attachmentBehaviour =
			BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);
		if (attachmentBehaviour == null)
			return;

		BlockState bracket = attachmentBehaviour.getBracket();
		if (bracket == null)
			return;

		BlockModelLayers.modelOf(bracket)
			.collectParts(level, pos, state, random, parts);
	}

}
