package com.simibubi.create.foundation.model;

import java.util.Map;
import java.util.function.Function;

import com.simibubi.create.foundation.block.render.CustomBlockModels;
import com.simibubi.create.foundation.item.render.CustomItemModels;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;

import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Replaces baked models with Create's own wrappers, once per resource reload.
 *
 * <p>The hook is the same event as before, but what it hands over changed shape completely. 26.1's
 * {@link ModelBakery.BakingResult} holds {@code Map<BlockState, BlockStateModel>} and
 * {@code Map<Identifier, ItemModel>}: block models are keyed by the state itself and item models by
 * the item's id. The {@code ModelResourceLocation} that used to address both, and
 * {@code BlockModelShaper.stateToModelLocation} which built it, are gone - and with them the reason
 * this class had to enumerate model locations at all. It enumerates block states instead, which is
 * what it was really after.
 */
public class ModelSwapper {

	protected CustomBlockModels customBlockModels = new CustomBlockModels();
	protected CustomItemModels customItemModels = new CustomItemModels();

	public CustomBlockModels getCustomBlockModels() {
		return customBlockModels;
	}

	public CustomItemModels getCustomItemModels() {
		return customItemModels;
	}

	public void onModelBake(ModelEvent.ModifyBakingResult event) {
		ModelBakery.BakingResult result = event.getBakingResult();
		Map<BlockState, BlockStateModel> blockStateModels = result.blockStateModels();
		Map<Identifier, ItemModel> itemModels = result.itemStackModels();

		customBlockModels.forEach((block, modelFunc) -> swapBlockModels(blockStateModels, block, modelFunc));
		customItemModels.forEach((item, modelFunc) -> swapItemModel(itemModels, item, modelFunc));
		CustomRenderedItems.forEach((item, renderer) -> swapItemModel(itemModels, item,
			original -> new CustomRenderedItemModel(original, renderer)));
	}

	public void registerListeners(IEventBus modEventBus) {
		modEventBus.addListener(this::onModelBake);
	}

	/**
	 * Wraps the model of every state this block can take. The states are the keys of the baking
	 * result, so a state with no baked model is left alone rather than given a wrapper around null.
	 */
	public static <T extends BlockStateModel> void swapBlockModels(Map<BlockState, BlockStateModel> models, Block block,
		Function<BlockStateModel, T> factory) {
		for (BlockState state : block.getStateDefinition()
			.getPossibleStates()) {
			BlockStateModel original = models.get(state);
			if (original == null)
				continue;
			models.put(state, factory.apply(original));
		}
	}

	public static <T extends ItemModel> void swapItemModel(Map<Identifier, ItemModel> models, Item item,
		Function<ItemModel, T> factory) {
		Identifier id = RegisteredObjectsHelper.getKeyOrThrow(item);
		ItemModel original = models.get(id);
		if (original == null)
			return;
		models.put(id, factory.apply(original));
	}

}
