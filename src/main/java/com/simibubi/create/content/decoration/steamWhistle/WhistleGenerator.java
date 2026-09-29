package com.simibubi.create.content.decoration.steamWhistle;

import net.minecraft.client.data.models.MultiVariant;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.simibubi.create.foundation.data.CreateBlockstateProvider;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.SpecialBlockStateGen;
import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import com.tterrag.registrate.providers.generators.ModelFile;

public class WhistleGenerator extends SpecialBlockStateGen {

	@Override
	protected int getXRotation(BlockState state) {
		return 0;
	}

	@Override
	protected int getYRotation(BlockState state) {
		return horizontalAngle(state.getValue(WhistleBlock.FACING));
	}

	@Override
	public <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator provGenerator,
		BlockState state) {
		CreateBlockstateProvider prov = CreateBlockstateProvider.wrap(provGenerator);
		String wall = state.getValue(WhistleBlock.WALL) ? "wall" : "floor";
		String size = state.getValue(WhistleBlock.SIZE)
			.getSerializedName();
		boolean powered = state.getValue(WhistleBlock.POWERED);
		ModelFile model = CreateBlockstateProvider.file(AssetLookup.partialBaseModel(ctx, prov, size, wall));
		if (!powered)
			return CreateBlockstateProvider.toMultiVariant(model);
		Identifier parentLocation = model.getLocation();
		return CreateBlockstateProvider.toMultiVariant(prov.models()
			.withExistingParent(parentLocation.getPath() + "_powered", parentLocation)
			.texture("2", Create.asResource("block/copper_redstone_plate_powered")));
	}

}
