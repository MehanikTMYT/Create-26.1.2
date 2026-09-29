package com.simibubi.create.foundation.block.render;

import java.util.IdentityHashMap;
import java.util.Map;

import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Block models Create replaces after baking.
 *
 * <p>The wrapped type is a {@link BlockStateModel} now. Until 26.1 every model was a
 * {@code BakedModel} addressed by a {@code ModelResourceLocation}; 26.1 hands the baking result out
 * as a map keyed by {@code BlockState} directly, so the location no longer appears anywhere in this
 * path - see {@link com.simibubi.create.foundation.model.ModelSwapper}.
 */
public class CustomBlockModels {

	private final Multimap<Identifier, NonNullFunction<BlockStateModel, ? extends BlockStateModel>> modelFuncs = MultimapBuilder.hashKeys().arrayListValues().build();
	private final Map<Block, NonNullFunction<BlockStateModel, ? extends BlockStateModel>> finalModelFuncs = new IdentityHashMap<>();
	private boolean funcsLoaded = false;

	public void register(Identifier block, NonNullFunction<BlockStateModel, ? extends BlockStateModel> func) {
		modelFuncs.put(block, func);
	}

	public void forEach(NonNullBiConsumer<Block, NonNullFunction<BlockStateModel, ? extends BlockStateModel>> consumer) {
		loadEntriesIfMissing();
		finalModelFuncs.forEach(consumer);
	}

	private void loadEntriesIfMissing() {
		if (!funcsLoaded) {
			loadEntries();
			funcsLoaded = true;
		}
	}

	private void loadEntries() {
		finalModelFuncs.clear();
		modelFuncs.asMap().forEach((location, funcList) -> {
			// Registry#get returns the holder now; the value lookup that takes an id is getValue.
			Block block = BuiltInRegistries.BLOCK.getValue(location);
			// getValue answers null for an unknown id where the old lookup answered air.
			if (block == null || block == Blocks.AIR) {
				return;
			}

			NonNullFunction<BlockStateModel, ? extends BlockStateModel> finalFunc = null;
			for (NonNullFunction<BlockStateModel, ? extends BlockStateModel> func : funcList) {
				if (finalFunc == null) {
					finalFunc = func;
				} else {
					finalFunc = finalFunc.andThen(func);
				}
			}

			finalModelFuncs.put(block, finalFunc);
		});
	}

}
