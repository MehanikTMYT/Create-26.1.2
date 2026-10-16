package com.simibubi.create.foundation.data;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.CasingConnectivity;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Client halves of {@link CreateRegistrate}'s model/connectivity callbacks.
 *
 * <p>PORT(26.1): these used to be {@code @OnlyIn(Dist.CLIENT)} methods of CreateRegistrate. {@code @OnlyIn} no
 * longer strips members, and the bytecode verifier loaded the client types used in their bodies (for example
 * {@code CTModel} returned as {@code BlockStateModel}) as soon as CreateRegistrate was loaded - which crashed
 * Create's static init on a dedicated server. Only ever called from {@code executeOnClientOnly}.
 */
final class CreateRegistrateClient {
	private CreateRegistrateClient() {
	}

	static <T extends Block> void registerCasingConnectivity(T entry, BiConsumer<T, CasingConnectivity> consumer) {
		consumer.accept(entry, CreateClient.CASING_CONNECTIVITY);
	}

	static void registerBlockModel(Block entry, Supplier<NonNullFunction<BlockStateModel, ? extends BlockStateModel>> func) {
		CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(RegisteredObjectsHelper.getKeyOrThrow(entry), func.get());
	}

	static void registerItemModel(Item entry, Supplier<NonNullFunction<ItemModel, ? extends ItemModel>> func) {
		CreateClient.MODEL_SWAPPER.getCustomItemModels().register(RegisteredObjectsHelper.getKeyOrThrow(entry), func.get());
	}

	static void registerCTBehviour(Block entry, Supplier<ConnectedTextureBehaviour> behaviorSupplier) {
		ConnectedTextureBehaviour behavior = behaviorSupplier.get();
		CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(RegisteredObjectsHelper.getKeyOrThrow(entry),
			model -> new CTModel(model, behavior));
	}
}
