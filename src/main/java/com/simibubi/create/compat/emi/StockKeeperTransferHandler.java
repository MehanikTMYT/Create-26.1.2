package com.simibubi.create.compat.emi;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestMenu;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;
import com.simibubi.create.foundation.recipe.RecipeData;
import com.simibubi.create.foundation.utility.CreateLang;

import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.render.EmiTooltipComponents;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Orders a recipe's ingredients from a Stock Keeper (the JEI transfer button's behaviour). The "inventory" EMI checks
 * the recipe against is the network's last stock snapshot, so EMI marks what is not in stock.
 */
@ParametersAreNonnullByDefault
public class StockKeeperTransferHandler implements EmiRecipeHandler<StockKeeperRequestMenu> {
	private static final EmiPlayerInventory EMPTY = new EmiPlayerInventory(List.of());

	@Override
	public EmiPlayerInventory getInventory(AbstractContainerScreen<StockKeeperRequestMenu> screen) {
		InventorySummary summary = screen.getMenu().contentHolder.getLastClientsideStockSnapshotAsSummary();
		if (summary == null)
			return EMPTY;
		List<EmiStack> stacks = new ArrayList<>();
		for (BigItemStack stack : summary.getStacksByCount())
			stacks.add(EmiStack.of(stack.stack, stack.count));
		return new EmiPlayerInventory(stacks);
	}

	@Override
	public boolean supportsRecipe(EmiRecipe recipe) {
		Recipe<?> backing = backingRecipe(recipe);
		return backing != null && RecipeData.ingredients(backing)
			.size() <= 9;
	}

	@Override
	public boolean canCraft(EmiRecipe recipe, EmiCraftContext<StockKeeperRequestMenu> context) {
		return problem(recipe, context) == null;
	}

	@Override
	public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<StockKeeperRequestMenu> context) {
		Component problem = problem(recipe, context);
		if (problem == null)
			return EmiRecipeHandler.super.getTooltip(recipe, context);
		return List.of(EmiTooltipComponents.of(problem));
	}

	@Override
	public boolean craft(EmiRecipe recipe, EmiCraftContext<StockKeeperRequestMenu> context) {
		if (problem(recipe, context) != null || !(context.getScreen() instanceof StockKeeperRequestScreen screen))
			return false;
		Recipe<?> backing = backingRecipe(recipe);
		CraftableBigItemStack cbis = new CraftableBigItemStack(RecipeData.result(backing), backing);
		screen.recipesToOrder.add(cbis);
		screen.searchBox.setValue("");
		screen.refreshSearchNextTick = true;
		screen.requestCraftable(cbis, context.getAmount() > 1 ? cbis.stack.getMaxStackSize() : 1);
		Minecraft.getInstance()
			.setScreen(screen);
		return true;
	}

	private static @Nullable Recipe<?> backingRecipe(EmiRecipe recipe) {
		RecipeHolder<?> holder = recipe.getBackingRecipe();
		return holder == null ? null : holder.value();
	}

	private static @Nullable Component problem(EmiRecipe recipe, EmiCraftContext<StockKeeperRequestMenu> context) {
		if (!(context.getScreen() instanceof StockKeeperRequestScreen screen))
			return CreateLang.translate("gui.stock_keeper.not_in_stock")
				.component();
		Recipe<?> backing = backingRecipe(recipe);
		if (backing == null)
			return CreateLang.translate("gui.stock_keeper.not_in_stock")
				.component();
		for (CraftableBigItemStack cbis : screen.recipesToOrder)
			if (cbis.recipe == backing)
				return CreateLang.translate("gui.stock_keeper.already_ordering_recipe")
					.component();
		if (screen.itemsToOrder.size() >= 9)
			return CreateLang.translate("gui.stock_keeper.slots_full")
				.component();
		if (screen.getMenu().contentHolder.getLastClientsideStockSnapshotAsSummary() == null
			|| !context.getInventory()
			.canCraft(recipe))
			return CreateLang.translate("gui.stock_keeper.not_in_stock")
				.component();
		ItemStack result = RecipeData.result(backing);
		if (result.isEmpty())
			return CreateLang.translate("gui.stock_keeper.recipe_result_empty")
				.component();
		return null;
	}
}
