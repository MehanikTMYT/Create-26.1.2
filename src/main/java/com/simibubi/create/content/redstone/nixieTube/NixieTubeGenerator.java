package com.simibubi.create.content.redstone.nixieTube;

import net.minecraft.client.data.models.MultiVariant;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.simibubi.create.foundation.data.CreateBlockstateProvider;
import com.simibubi.create.content.redstone.nixieTube.DoubleFaceAttachedBlock.DoubleAttachFace;
import com.simibubi.create.foundation.data.SpecialBlockStateGen;
import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import com.tterrag.registrate.providers.generators.ModelFile;

public class NixieTubeGenerator extends SpecialBlockStateGen {

	@Override
	protected int getXRotation(BlockState state) {
		return state.getValue(NixieTubeBlock.FACE)
			.xRot();
	}

	@Override
	protected int getYRotation(BlockState state) {
		DoubleAttachFace face = state.getValue(NixieTubeBlock.FACE);
		return horizontalAngle(state.getValue(NixieTubeBlock.FACING))
			+ (face == DoubleAttachFace.WALL || face == DoubleAttachFace.WALL_REVERSED ? 180 : 0);
	}

	@Override
	public <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator provGenerator,
		BlockState state) {
		CreateBlockstateProvider prov = CreateBlockstateProvider.wrap(provGenerator);
		return CreateBlockstateProvider.toMultiVariant(prov.models()
			.withExistingParent(ctx.getName(), prov.modLoc("block/nixie_tube/block")));
	}

}
