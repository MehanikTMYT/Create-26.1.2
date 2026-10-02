package com.simibubi.create.content.redstone.diodes;

import com.simibubi.create.foundation.data.CreateItemModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.simibubi.create.foundation.data.CreateBlockstateProvider;
import java.util.List;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.data.SpecialBlockStateGen;
import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import com.tterrag.registrate.providers.generators.BlockModelProvider;
import com.tterrag.registrate.providers.generators.ItemModelBuilder;
import com.tterrag.registrate.providers.generators.ModelFile;
import com.tterrag.registrate.providers.generators.ModelFile.ExistingModelFile;

public abstract class AbstractDiodeGenerator extends SpecialBlockStateGen {

	private List<ModelFile> models;

	public static <I extends BlockItem> void diodeItemModel(DataGenContext<Item, I> c, CreateItemModelProvider p) {
		String name = c.getName();
		String path = "block/diodes/";
		ItemModelBuilder builder = p.withExistingParent(name, p.modLoc(path + name));
		// PORT(26.1): Registrate's string texture() writes the path verbatim (NeoForge 1.21 resolved it in the model's
		// namespace), so the texture id is given explicitly.
		builder.texture("top", p.modLoc(path + name + "/item"));
	}

	@Override
	protected final int getXRotation(BlockState state) {
		return 0;
	}

	@Override
	protected final int getYRotation(BlockState state) {
		return horizontalAngle(state.getValue(AbstractDiodeBlock.FACING));
	}

	protected abstract <T extends Block> List<ModelFile> createModels(DataGenContext<Block, T> ctx,
																	  BlockModelProvider prov);

	protected abstract int getModelIndex(BlockState state);

	@Override
	public final <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator provGenerator,
		BlockState state) {
		CreateBlockstateProvider prov = CreateBlockstateProvider.wrap(provGenerator);
		if (models == null)
			models = createModels(ctx, prov.models());
		return CreateBlockstateProvider.toMultiVariant(models.get(getModelIndex(state)));
	}

	protected ExistingModelFile existingModel(BlockModelProvider prov, String name) {
		return prov.getExistingFile(existing(name));
	}

	protected Identifier existing(String name) {
		return Create.asResource("block/diodes/" + name);
	}

	protected <T extends Block> Identifier texture(DataGenContext<Block, T> ctx, String name) {
		return Create.asResource("block/diodes/" + ctx.getName() + "/" + name);
	}

	protected Identifier poweredTorch() {
		return Identifier.withDefaultNamespace("block/redstone_torch");
	}

}
