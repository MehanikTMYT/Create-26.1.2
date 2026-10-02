package com.simibubi.create.compat.recipeViewerCommon.layout;

/**
 * The slots of one recipe display, independent of the recipe viewer. Positions are those of the 16x16 stack area
 * (a slot frame is usually drawn one pixel outside it), as Create's categories always used them.
 */
public interface RecipeLayoutBuilder {
	RecipeSlotBuilder addSlot(SlotRole role, int x, int y);

	/** Ingredients that count for lookups but are not shown (e.g. repeated sequenced assembly steps). */
	RecipeSlotBuilder addInvisibleIngredients(SlotRole role);
}
