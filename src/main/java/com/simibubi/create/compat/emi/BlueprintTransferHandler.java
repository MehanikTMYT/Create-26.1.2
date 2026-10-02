package com.simibubi.create.compat.emi;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.content.equipment.blueprint.BlueprintAssignCompleteRecipePacket;
import com.simibubi.create.content.equipment.blueprint.BlueprintMenu;
import com.simibubi.create.foundation.networking.CreateNetwork;

import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Fills a crafting blueprint with a crafting recipe from EMI (no items are moved, the recipe is assigned). */
@ParametersAreNonnullByDefault
public class BlueprintTransferHandler implements EmiRecipeHandler<BlueprintMenu> {
	private static final EmiPlayerInventory EMPTY = new EmiPlayerInventory(List.of());

	@Override
	public EmiPlayerInventory getInventory(AbstractContainerScreen<BlueprintMenu> screen) {
		return EMPTY;
	}

	@Override
	public boolean supportsRecipe(EmiRecipe recipe) {
		RecipeHolder<?> holder = recipe.getBackingRecipe();
		return holder != null && holder.value() instanceof CraftingRecipe;
	}

	@Override
	public boolean canCraft(EmiRecipe recipe, EmiCraftContext<BlueprintMenu> context) {
		return true;
	}

	@Override
	public boolean craft(EmiRecipe recipe, EmiCraftContext<BlueprintMenu> context) {
		RecipeHolder<?> holder = recipe.getBackingRecipe();
		if (holder == null)
			return false;
		Minecraft.getInstance()
			.setScreen(context.getScreen());
		CreateNetwork.sendToServer(new BlueprintAssignCompleteRecipePacket(holder.id()
			.identifier()));
		return true;
	}
}
