package com.simibubi.create.compat.emi;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.AllCreativeModeTabs;
import com.simibubi.create.AllFluids;
import com.simibubi.create.AllMenuTypes;
import com.simibubi.create.Create;
import com.simibubi.create.compat.recipeViewerCommon.CreateRecipeCategories;
import com.simibubi.create.compat.recipeViewerCommon.RecipeViewerRecipes;
import com.simibubi.create.compat.recipeViewerCommon.ToolboxColoringRecipeMaker;
import com.simibubi.create.compat.recipeViewerCommon.category.CreateRecipeCategory;
import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.simibubi.create.content.equipment.blueprint.BlueprintScreen;
import com.simibubi.create.content.fluids.potion.PotionFluid;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelSetItemScreen;
import com.simibubi.create.content.logistics.filter.AttributeFilterScreen;
import com.simibubi.create.content.logistics.filter.FilterScreen;
import com.simibubi.create.content.logistics.filter.PackageFilterScreen;
import com.simibubi.create.content.logistics.redstoneRequester.RedstoneRequesterScreen;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerScreen;
import com.simibubi.create.content.trains.schedule.ScheduleScreen;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.item.TagDependentIngredientItem;
import com.simibubi.create.foundation.recipe.RecipeData;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Create's EMI integration: its recipe categories (shared with any recipe viewer through {@code recipeViewerCommon}),
 * workstations, potion fluids, ghost slot drag-and-drop, blueprint / stock keeper recipe transfer and the stock
 * keeper's hovered stacks.
 *
 * <p>PORT(26.1): replaces the JEI plugin. EMI is the recipe viewer the 26.1 mod set uses (as EMI Compendium does), and
 * this follows the same plugin pattern ({@code @EmiEntrypoint}).
 */
@EmiEntrypoint
@ParametersAreNonnullByDefault
public final class CreateEmiPlugin implements EmiPlugin {

	@Override
	public void register(EmiRegistry registry) {
		RecipeMap recipeMap = registry.getRecipeMap();
		RecipeViewerRecipes.setSource(() -> recipeMap);

		hideStacks(registry);
		addPotionFluids(registry);

		List<CreateRecipeCategory<?>> categories = CreateRecipeCategories.create(CreateEmiPlugin::indexItems,
			CreateEmiPlugin::indexFluids);
		List<Registered<?>> registered = new ArrayList<>();
		for (CreateRecipeCategory<?> category : categories) {
			EmiRecipeCategory emiCategory = emiCategory(category);
			registry.addCategory(emiCategory);
			for (ItemStack catalyst : category.getCatalysts())
				registry.addWorkstation(emiCategory, EmiStack.of(catalyst));
			registered.add(new Registered<>(category, emiCategory));
		}

		// The spout / drain categories generate recipes from the full item and fluid lists, which EMI builds after
		// plugins register; all categories are filled at that point so they share one recipe source.
		registry.addDeferredRecipes(consumer -> {
			RecipeViewerRecipes.setSource(() -> recipeMap);
			Set<Identifier> ownIds = new HashSet<>();
			for (Registered<?> entry : registered)
				entry.addRecipes(consumer, recipeMap, ownIds);
		});

		ToolboxColoringRecipeMaker.createRecipes()
			.forEach(holder -> registry.addRecipe(new EmiCraftingRecipe(RecipeData.ingredients(holder.value())
				.stream()
				.map(EmiIngredient::of)
				.toList(), EmiStack.of(RecipeData.result(holder.value())), synthetic(holder.id()
				.identifier()), true)));

		registry.addGenericExclusionArea((screen, consumer) -> {
			if (screen instanceof AbstractSimiContainerScreen<?> simi)
				simi.getExtraAreas()
					.forEach(r -> consumer.accept(new Bounds(r.getX(), r.getY(), r.getWidth(), r.getHeight())));
		});

		// EMI matches drag-drop handlers by the screen's exact class (not subclasses), so each concrete filter
		// screen is registered; JEI's handler on AbstractFilterScreen covered all of them.
		addDragDrop(registry, FilterScreen.class);
		addDragDrop(registry, AttributeFilterScreen.class);
		addDragDrop(registry, PackageFilterScreen.class);
		addDragDrop(registry, BlueprintScreen.class);
		addDragDrop(registry, LinkedControllerScreen.class);
		addDragDrop(registry, ScheduleScreen.class);
		addDragDrop(registry, RedstoneRequesterScreen.class);
		addDragDrop(registry, FactoryPanelSetItemScreen.class);

		registry.addRecipeHandler(AllMenuTypes.CRAFTING_BLUEPRINT.get(), new BlueprintTransferHandler());
		registry.addRecipeHandler(AllMenuTypes.STOCK_KEEPER_REQUEST.get(), new StockKeeperTransferHandler());

		registry.addStackProvider(StockKeeperRequestScreen.class, (screen, x, y) -> screen.getHoveredIngredient(x, y)
			.map(pair -> new EmiStackInteraction(EmiStack.of(pair.getFirst())))
			.orElse(EmiStackInteraction.EMPTY));
	}

	private record Registered<T extends Recipe<?>>(CreateRecipeCategory<T> category, EmiRecipeCategory emiCategory) {
		void addRecipes(Consumer<EmiRecipe> consumer, RecipeMap recipeMap, Set<Identifier> ownIds) {
			category.getRecipes()
				.forEach(holder -> consumer.accept(new CreateEmiRecipe<>(emiCategory, category, holder,
					isOwnRecipe(holder, recipeMap) && ownIds.add(holder.id()
						.identifier()))));
		}
	}

	/** A recipe of one of Create's types, as loaded (not converted or generated); the first category showing it owns its id. */
	private static boolean isOwnRecipe(RecipeHolder<?> holder, RecipeMap recipeMap) {
		RecipeHolder<?> loaded = recipeMap.byKey(holder.id());
		if (loaded == null || loaded.value() != holder.value())
			return false;
		Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value()
			.getType());
		return type != null && type.getNamespace()
			.equals(Create.ID);
	}

	/** EMI's form for ids of recipes that are not in the recipe manager: the path starts with '/'. */
	private static Identifier synthetic(Identifier id) {
		return id.withPath("/" + id.getPath());
	}

	private static EmiRecipeCategory emiCategory(CreateRecipeCategory<?> category) {
		GuiDrawable icon = category.getIcon();
		Component title = category.getTitle();
		return new EmiRecipeCategory(category.getId(), (graphics, x, y, delta) -> icon.draw(graphics, x, y)) {
			@Override
			public Component getName() {
				return title;
			}
		};
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void addDragDrop(EmiRegistry registry, Class<? extends Screen> screen) {
		registry.addDragDropHandler((Class) screen, (EmiDragDropHandler) new GhostIngredientHandler<>());
	}

	private static void hideStacks(EmiRegistry registry) {
		Predicate<Item> hidden = AllCreativeModeTabs.hiddenFromRecipeViewers();
		registry.removeEmiStacks(stack -> {
			if (!(stack.getKey() instanceof Item item))
				return false;
			if (item instanceof TagDependentIngredientItem tagDependent && tagDependent.shouldHide())
				return true;
			return hidden.test(item);
		});
	}

	/**
	 * One potion fluid per distinct effect set, as the JEI plugin's extra ingredients were, compared by components so
	 * the potions stay apart.
	 */
	private static void addPotionFluids(EmiRegistry registry) {
		PotionFluid potionFluid = AllFluids.POTION.get();
		registry.setDefaultComparison(potionFluid.getSource(), Comparison.compareComponents());
		registry.setDefaultComparison(potionFluid.getFlowing(), Comparison.compareComponents());

		if (Minecraft.getInstance().level == null)
			return;
		List<Reference<Potion>> potions = Minecraft.getInstance().level.registryAccess()
			.lookupOrThrow(Registries.POTION)
			.listElements()
			.toList();
		Set<Set<Holder<MobEffect>>> visitedEffects = new HashSet<>();
		for (Reference<Potion> potion : potions) {
			PotionContents potionContents = new PotionContents(potion);
			if (potionContents.hasEffects()) {
				Set<Holder<MobEffect>> effectSet = new HashSet<>();
				potionContents.forEachEffect(mei -> effectSet.add(mei.getEffect()), 1.0F);
				if (!visitedEffects.add(effectSet))
					continue;
			}
			registry.addEmiStack(NeoForgeEmiStack.of(PotionFluid.of(1000, potionContents, PotionFluid.BottleType.REGULAR)));
		}
	}

	private static Collection<ItemStack> indexItems() {
		List<ItemStack> stacks = new ArrayList<>();
		for (EmiStack stack : EmiApi.getIndexStacks())
			if (stack.getKey() instanceof Item)
				stacks.add(stack.getItemStack());
		return stacks;
	}

	private static Collection<FluidStack> indexFluids() {
		List<FluidStack> stacks = new ArrayList<>();
		for (EmiStack stack : EmiApi.getIndexStacks())
			if (stack.getKey() instanceof Fluid fluid)
				stacks.add(new FluidStack(fluid, 1000, stack.getComponentChanges()));
		return stacks;
	}
}
