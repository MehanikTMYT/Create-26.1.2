package com.simibubi.create.compat.recipeViewerCommon.layout;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Draws a slot's item stack in place of the default 16x16 rendering. */
public interface SlotRenderer {
	int getWidth();

	int getHeight();

	void render(GuiGraphicsExtractor graphics, ItemStack stack);
}
