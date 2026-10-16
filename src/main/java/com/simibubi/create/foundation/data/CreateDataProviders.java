package com.simibubi.create.foundation.data;

import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import com.tterrag.registrate.util.nullness.NonNullSupplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Entry points that adapt Create's old-vocabulary datagen callbacks to Registrate's 26.1 builders.
 *
 * <p>PORT(26.1): these used to be {@code CreateBlockstateProvider.of} / {@code CreateItemModelProvider.of}. Both
 * providers extend Registrate generators whose superclasses ({@code BlockModelGenerators}, {@code ItemModelGenerators})
 * are client-only in 26.1, and the factories were called from common registration code ({@code AllBlocks},
 * {@code AllItems}, addons) - so resolving them loaded the providers and crashed a dedicated server. This class has
 * no client supertypes; the providers are only touched inside the returned suppliers, which run during datagen.
 *
 * <p>The callback itself is passed as a supplier too: creating a lambda whose parameter is typed
 * {@code CreateBlockstateProvider} resolves that class (invokedynamic method type), so call sites write
 * {@code blockstate(() -> (ctx, prov) -> ...)} and the callback is only built when datagen asks for it.
 */
public final class CreateDataProviders {
	private CreateDataProviders() {
	}

	/** Adapts a callback written against {@link CreateBlockstateProvider} to {@code BlockBuilder#blockstate}. */
	public static <T extends Block> NonNullSupplier<NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator>> blockstate(
		NonNullSupplier<NonNullBiConsumer<DataGenContext<Block, T>, ? super CreateBlockstateProvider>> callback) {
		return () -> (ctx, generator) -> {
			CreateBlockstateProvider provider = CreateBlockstateProvider.wrap(generator);
			callback.get().accept(ctx, provider);
			provider.flush();
		};
	}

	/** Adapts a callback written against {@link CreateItemModelProvider} to {@code ItemBuilder#model}. */
	public static <T extends Item> NonNullSupplier<NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator>> itemModel(
		NonNullSupplier<NonNullBiConsumer<DataGenContext<Item, T>, ? super CreateItemModelProvider>> callback) {
		return () -> (ctx, generator) -> {
			CreateItemModelProvider provider = CreateItemModelProvider.wrap(generator);
			callback.get().accept(ctx, provider);
			provider.bindDefault(ctx);
		};
	}
}
