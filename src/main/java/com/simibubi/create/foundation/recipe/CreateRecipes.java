package com.simibubi.create.foundation.recipe;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllRecipeTypes;

import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * Recipe lookup for code shared by the logical sides.
 *
 * <p>PORT(26.1): {@code Level#getRecipeManager()} is gone. A server level exposes its {@link RecipeManager} through
 * {@code recipeAccess()}, but a client level no longer holds the recipes at all - it only knows what the recipe book
 * displays. NeoForge re-adds client access explicitly: the server lists the recipe types to send in
 * {@link OnDatapackSyncEvent}, and the client receives them as a {@link RecipeMap} (see
 * {@code CreateClientRecipes}). Create's client features (goggle/blueprint previews, the factory panel, JEI) read
 * that map through this class, so both sides use one API and one set of recipe types.
 */
@EventBusSubscriber
public final class CreateRecipes {

	private static volatile RecipeMap clientRecipes = RecipeMap.EMPTY;

	private CreateRecipes() {
	}

	/** The recipes visible from {@code level}: all of them on the server, the synced types on the client. */
	public static RecipeMap map(Level level) {
		if (level.recipeAccess() instanceof RecipeManager manager)
			return manager.recipeMap();
		return clientRecipes;
	}

	public static Collection<RecipeHolder<?>> all(Level level) {
		return map(level).values();
	}

	public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> byType(Level level,
		RecipeType<T> type) {
		return map(level).byType(type);
	}

	public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> getRecipeFor(
		RecipeType<T> type, I input, Level level) {
		return map(level).getRecipesFor(type, input, level)
			.findFirst();
	}

	public static Optional<RecipeHolder<?>> byKey(Level level, ResourceKey<Recipe<?>> key) {
		return Optional.ofNullable(map(level).byKey(key));
	}

	/**
	 * The old {@code RecipeManager#getRemainingItemsFor}: the matching recipe's remainders, or the inputs' own
	 * crafting remainders when nothing matches.
	 */
	public static <I extends RecipeInput, T extends Recipe<I>> NonNullList<ItemStack> getRemainingItemsFor(
		RecipeType<T> type, I input, Level level) {
		Optional<RecipeHolder<T>> recipe = getRecipeFor(type, input, level);
		if (recipe.isPresent() && recipe.get()
			.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe crafting
			&& input instanceof net.minecraft.world.item.crafting.CraftingInput craftingInput)
			return crafting.getRemainingItems(craftingInput);
		NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
		for (int i = 0; i < remaining.size(); i++)
			remaining.set(i, com.simibubi.create.foundation.item.ItemHelper.craftingRemainder(input.getItem(i)));
		return remaining;
	}

	/** Called by the client when NeoForge delivers the synced recipes. */
	public static void setClientRecipes(@Nullable RecipeMap recipes) {
		clientRecipes = recipes == null ? RecipeMap.EMPTY : recipes;
	}

	/** Recipe types Create's client features need; everything else stays server-side. */
	public static Set<RecipeType<?>> clientRecipeTypes() {
		Set<RecipeType<?>> types = new LinkedHashSet<>();
		for (AllRecipeTypes type : AllRecipeTypes.values())
			types.add(type.getType());
		types.add(RecipeType.CRAFTING);
		types.add(RecipeType.SMELTING);
		types.add(RecipeType.BLASTING);
		types.add(RecipeType.SMOKING);
		types.add(RecipeType.CAMPFIRE_COOKING);
		types.add(RecipeType.STONECUTTING);
		return types;
	}

	@SubscribeEvent
	public static void onDatapackSync(OnDatapackSyncEvent event) {
		event.sendRecipes(clientRecipeTypes());
	}
}
