package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.item.ItemHelper;
import com.simibubi.create.foundation.recipe.CreateRecipes;
import com.simibubi.create.foundation.recipe.RecipeData;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Recipe lookups for Create's recipe-viewer categories (formerly static helpers on the JEI plugin). The viewer
 * integration sets the recipe source it was handed (EMI: its registry's recipe map); otherwise the client's synced
 * recipes are used.
 */
public final class RecipeViewerRecipes {

	private static @Nullable Supplier<RecipeMap> source;

	private RecipeViewerRecipes() {}

	public static void setSource(@Nullable Supplier<RecipeMap> recipes) {
		source = recipes;
	}

	private static RecipeMap recipes() {
		return source != null ? source.get() : CreateRecipes.map(CreateClientAccess.level());
	}

	public static void consumeAllRecipes(Consumer<? super RecipeHolder<?>> consumer) {
		recipes().values()
			.forEach(consumer);
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static void consumeTypedRecipes(Consumer<RecipeHolder<?>> consumer, RecipeType<?> type) {
		Collection<? extends RecipeHolder<?>> recipes = recipes().byType((RecipeType) type);
		recipes.forEach(consumer);
	}

	public static List<RecipeHolder<?>> getTypedRecipes(RecipeType<?> type) {
		List<RecipeHolder<?>> recipes = new ArrayList<>();
		consumeTypedRecipes(recipes::add, type);
		return recipes;
	}

	public static List<RecipeHolder<?>> getTypedRecipesExcluding(RecipeType<?> type, Predicate<RecipeHolder<?>> exclusionPred) {
		List<RecipeHolder<?>> recipes = getTypedRecipes(type);
		recipes.removeIf(exclusionPred);
		return recipes;
	}

	public static boolean doInputsMatch(Recipe<?> recipe1, Recipe<?> recipe2) {
		List<Ingredient> ingredients1 = RecipeData.ingredients(recipe1);
		List<Ingredient> ingredients2 = RecipeData.ingredients(recipe2);
		if (ingredients1.isEmpty() || ingredients2.isEmpty())
			return false;
		ItemStack[] matchingStacks = ItemHelper.stacks(ingredients1.getFirst());
		if (matchingStacks.length == 0)
			return false;
		return ingredients2.getFirst()
			.test(matchingStacks[0]);
	}

	public static boolean doOutputsMatch(Recipe<?> recipe1, Recipe<?> recipe2) {
		return ItemHelper.sameItem(RecipeData.result(recipe1), RecipeData.result(recipe2));
	}
}
