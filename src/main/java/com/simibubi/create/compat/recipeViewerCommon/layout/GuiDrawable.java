package com.simibubi.create.compat.recipeViewerCommon.layout;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Something drawn at a position in a recipe display: a background, icon, slot frame or animation. */
public interface GuiDrawable {
	int getWidth();

	int getHeight();

	void draw(GuiGraphicsExtractor graphics, int x, int y);
}
