package com.simibubi.create.foundation.recipe;

import java.util.List;
import java.util.Optional;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;

import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * Ingredients and results of arbitrary recipes.
 *
 * <p>PORT(26.1): {@code Recipe#getIngredients()} and {@code Recipe#getResultItem(RegistryAccess)} are gone from the
 * recipe contract. Each recipe class now keeps its own data ({@code ShapedRecipe#getIngredients()} is a positional
 * {@code List<Optional<Ingredient>>}, {@code ShapelessRecipe#result()}, {@code SingleItemRecipe#input()}), and the
 * generic view is {@code placementInfo()} / {@code display()}. Callers that inspect foreign recipes (basin, press,
 * mixer, saw, recipe trie, stock keeper, JEI) go through this class.
 *
 * <p>The old API padded shaped grids with {@code Ingredient.EMPTY}; {@link #ingredients} returns only the real
 * ingredients and {@link #grid} keeps the positions (empty slots are {@link Optional#empty()}).
 */
public final class RecipeData {

	private RecipeData() {
	}

	/** The recipe's non-empty ingredients, one entry per consumed item. */
	public static List<Ingredient> ingredients(Recipe<?> recipe) {
		if (recipe instanceof ProcessingRecipe<?, ?> processing)
			return processing.getIngredients();
		if (recipe instanceof ShapedRecipe shaped)
			return shaped.getIngredients()
				.stream()
				.flatMap(Optional::stream)
				.toList();
		if (recipe instanceof SingleItemRecipe single)
			return List.of(single.input());
		return recipe.placementInfo()
			.ingredients();
	}

	/**
	 * Positional ingredients: a shaped recipe's grid in row-major order ({@code width * height} entries), otherwise
	 * {@link #ingredients} with every entry present.
	 */
	public static List<Optional<Ingredient>> grid(Recipe<?> recipe) {
		if (recipe instanceof ShapedRecipe shaped)
			return shaped.getIngredients();
		return ingredients(recipe).stream()
			.map(Optional::of)
			.toList();
	}

	/** A fresh copy of the recipe's primary result, or {@link ItemStack#EMPTY} if it has no static result. */
	public static ItemStack result(Recipe<?> recipe) {
		if (recipe instanceof ProcessingRecipe<?, ?> processing)
			// Fluid-only processing recipes (e.g. mixing into chocolate) have no item result: EMPTY, as 1.21's
			// getResultItem returned.
			return processing.getRollableResults()
				.isEmpty() ? ItemStack.EMPTY
				: processing.getResultItem()
					.create();
		if (recipe instanceof SequencedAssemblyRecipe sequenced)
			return sequenced.getResultItem()
				.create();
		if (recipe instanceof ShapelessRecipe shapeless && shapeless.result() != null)
			return shapeless.result()
				.create();
		if (recipe instanceof SingleItemRecipe single)
			return single.assemble(new SingleRecipeInput(ItemStack.EMPTY));
		return recipe.display()
			.stream()
			.findFirst()
			.map(display -> display.result()
				.resolveForFirstStack(ContextMap.EMPTY))
			.orElse(ItemStack.EMPTY);
	}
}
