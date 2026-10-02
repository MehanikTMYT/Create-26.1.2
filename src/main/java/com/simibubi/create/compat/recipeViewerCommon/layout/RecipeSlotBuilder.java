package com.simibubi.create.compat.recipeViewerCommon.layout;

import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public interface RecipeSlotBuilder {
	/** A frame drawn behind the slot, offset from the stack position (Create uses -1, -1). */
	RecipeSlotBuilder setBackground(GuiDrawable background, int xOffset, int yOffset);

	RecipeSlotBuilder addIngredients(Ingredient ingredient);

	RecipeSlotBuilder addItemStack(ItemStack stack);

	RecipeSlotBuilder addItemStacks(List<ItemStack> stacks);

	RecipeSlotBuilder addFluidStack(FluidStack stack);

	RecipeSlotBuilder addFluidIngredient(SizedFluidIngredient ingredient);

	/** Extra tooltip lines, computed from what the slot currently shows. */
	RecipeSlotBuilder addRichTooltipCallback(SlotTooltipCallback callback);

	/** Draws the item stacks itself (e.g. scaled down); the slot's size follows the renderer. */
	RecipeSlotBuilder setCustomRenderer(SlotRenderer renderer);
}
