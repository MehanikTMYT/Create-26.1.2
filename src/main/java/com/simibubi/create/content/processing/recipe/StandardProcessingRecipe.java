package com.simibubi.create.content.processing.recipe;

import javax.annotation.ParametersAreNonnullByDefault;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;

@ParametersAreNonnullByDefault
public abstract class StandardProcessingRecipe<T extends RecipeInput> extends ProcessingRecipe<T, ProcessingRecipeParams> {
	public StandardProcessingRecipe(IRecipeTypeInfo typeInfo, ProcessingRecipeParams params) {
		super(typeInfo, params);
	}

	@FunctionalInterface
	public interface Factory<R extends StandardProcessingRecipe<?>> extends ProcessingRecipe.Factory<ProcessingRecipeParams, R> {
		R create(ProcessingRecipeParams params);
	}

	public static class Builder<R extends StandardProcessingRecipe<?>>
		extends ProcessingRecipeBuilder<ProcessingRecipeParams, R, Builder<R>> {
		public Builder(Factory<R> factory, net.minecraft.resources.Identifier recipeId) {
			super(factory, recipeId);
		}
		@Override protected ProcessingRecipeParams createParams() { return new ProcessingRecipeParams(); }
		@Override public Builder<R> self() { return this; }
	}

	public static class Serializer<R extends StandardProcessingRecipe<?>> {
		private final Factory<R> factory;
		private final MapCodec<R> codec;
		private final StreamCodec<RegistryFriendlyByteBuf, R> streamCodec;

		public Serializer(Factory<R> factory) {
			this.factory = factory;
			this.codec = ProcessingRecipe.codec(factory, ProcessingRecipeParams.CODEC);
			this.streamCodec = ProcessingRecipe.streamCodec(factory, ProcessingRecipeParams.STREAM_CODEC);
		}

		public RecipeSerializer<R> serializer() {
			RecipeSerializer<R> serializer = new RecipeSerializer<>(codec, streamCodec);
			FACTORIES.put(serializer, factory);
			return serializer;
		}

		public Factory<R> factory() { return factory; }

		// PORT(26.1): a RecipeSerializer is a plain codec pair now, so the registry no longer hands back this
		// Serializer (and its factory). Datagen still needs the factory for a registered type; it is
		// remembered here, keyed by the exact serializer instance that was registered.
		private static final java.util.Map<RecipeSerializer<?>, Factory<?>> FACTORIES =
			java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());

		public static boolean isStandard(RecipeSerializer<?> registered) {
			return FACTORIES.containsKey(registered);
		}

		@SuppressWarnings("unchecked")
		public static <R extends StandardProcessingRecipe<?>> Serializer<R> of(RecipeSerializer<?> registered) {
			Factory<?> factory = FACTORIES.get(registered);
			if (factory == null)
				throw new IllegalStateException("Not a standard processing recipe serializer: " + registered);
			return new Serializer<>((Factory<R>) factory);
		}
	}
}
