package com.simibubi.create.foundation.data;

import java.util.function.Function;

import com.tterrag.registrate.providers.DataGenContext;
import com.simibubi.create.foundation.data.CreateBlockStateModels;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.client.data.models.MultiVariant;

public class AssetLookup {

	/**
	 * Custom block models packaged with other partials. Example:
	 * models/block/schematicannon/block.json <br>
	 * <br>
	 * Adding "powered", "vertical" will look for /block_powered_vertical.json
	 */
	// PORT(26.1): CreateBlockstateProvider overloads. Registrate's model generators extend the client-only
	// BlockModelGenerators; passing a CreateBlockstateProvider where a RegistrateBlockModelGenerator is expected makes
	// the bytecode verifier load that client hierarchy when common classes such as AllBlocks are linked, which
	// crashes a dedicated server. With an exact-type overload the call sites need no subtype check.
	public static MultiVariant partialBaseModel(DataGenContext<?, ?> ctx, CreateBlockstateProvider prov, String... suffix) {
		return partialBaseModel(ctx, (RegistrateBlockModelGenerator) prov, suffix);
	}

	public static MultiVariant standardModel(DataGenContext<?, ?> ctx, CreateBlockstateProvider prov) {
		return standardModel(ctx, (RegistrateBlockModelGenerator) prov);
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx, CreateBlockstateProvider prov) {
		return forPowered(ctx, (RegistrateBlockModelGenerator) prov);
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx, CreateBlockstateProvider prov,
		String path) {
		return forPowered(ctx, (RegistrateBlockModelGenerator) prov, path);
	}

	public static MultiVariant partialBaseModel(DataGenContext<?, ?> ctx, RegistrateBlockModelGenerator prov,
		String... suffix) {
		String string = "/block";
		for (String suf : suffix)
			if (!suf.isEmpty())
				string += "_" + suf;
		final String location = "block/" + ctx.getName() + string;
		return CreateBlockStateModels.model(prov.modLoc(location));
	}

	/**
	 * Custom block model from models/block/x.json
	 */
	public static MultiVariant standardModel(DataGenContext<?, ?> ctx, RegistrateBlockModelGenerator prov) {
		return CreateBlockStateModels.model(prov.modLoc("block/" + ctx.getName()));
	}

	/**
	 * Generate item model inheriting from a seperate model in
	 * models/block/x/item.json
	 */
	public static <I extends BlockItem> void customItemModel(DataGenContext<Item, I> ctx,
		RegistrateItemModelGenerator prov) {
		// 26.1.2: генератор пишет модель в вывод, а не возвращает строитель, который вызывающий достраивает.
		prov.generateBlockItem(ctx.getEntry(), "/item");
	}

	/**
	 * Generate item model inheriting from a seperate model in
	 * models/block/folders[0]/folders[1]/.../item.json "_" will be replaced by the
	 * item name
	 */
	public static <I extends BlockItem> NonNullBiConsumer<DataGenContext<Item, I>, CreateItemModelProvider> customBlockItemModel(
		String... folders) {
		return (c, p) -> {
			String path = "block";
			for (String string : folders)
				path += "/" + ("_".equals(string) ? c.getName() : string);
			p.withExistingParent(c.getName(), p.modLoc(path));
		};
	}

	public static <I extends Item> NonNullBiConsumer<DataGenContext<Item, I>, CreateItemModelProvider> customGenericItemModel(
		String... folders) {
		return (c, p) -> {
			String path = "block";
			for (String string : folders)
				path += "/" + ("_".equals(string) ? c.getName() : string);
			p.withExistingParent(c.getName(), p.modLoc(path));
		};
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx,
		RegistrateBlockModelGenerator prov) {
		return state -> state.getValue(BlockStateProperties.POWERED) ? partialBaseModel(ctx, prov, "powered")
			: partialBaseModel(ctx, prov);
	}

	public static Function<BlockState, MultiVariant> forPowered(DataGenContext<?, ?> ctx,
		RegistrateBlockModelGenerator prov, String path) {
		return state -> CreateBlockStateModels
			.model(prov.modLoc("block/" + path + (state.getValue(BlockStateProperties.POWERED) ? "_powered" : "")));
	}

	/**
	 * Модель индикатора собирается из родителя и подменённой текстуры, а не ссылается на готовый файл.
	 * Это единственное здесь, что требует построителя моделей, и оно ждёт батча «custom loaders / templates»
	 * вместе с остальными вызовами withExistingParent(...).texture(...).
	 */
	public static Function<BlockState, MultiVariant> withIndicator(DataGenContext<?, ?> ctx,
		CreateBlockstateProvider prov, Function<BlockState, MultiVariant> baseModelFunc, IntegerProperty property) {
		return state -> {
			Identifier baseModel = baseModelFunc.apply(state)
				.variants()
				.unwrap()
				.getFirst()
				.value()
				.modelLocation();
			Integer integer = state.getValue(property);
			return CreateBlockstateProvider.toMultiVariant(prov.models()
				.withExistingParent(ctx.getName() + "_" + integer, baseModel)
				.texture("indicator", "block/indicator/" + integer));
		};
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, CreateItemModelProvider> existingItemModel() {
		return (c, p) -> p.getExistingFile(p.modLoc("item/" + c.getName()));
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, CreateItemModelProvider> itemModel(String name) {
		return (c, p) -> p.getExistingFile(p.modLoc("item/" + name));
	}

	public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, CreateItemModelProvider> itemModelWithPartials() {
		return (c, p) -> p.withExistingParent("item/" + c.getName(), p.modLoc("item/" + c.getName() + "/item"));
	}

}
