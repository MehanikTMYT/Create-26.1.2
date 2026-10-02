package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class EmptyBackground implements GuiDrawable {

	private int width;
	private int height;

	public EmptyBackground(int width, int height) {
		this.width = width;
		this.height = height;
	}

	@Override
	public int getWidth() {
		return width;
	}

	@Override
	public int getHeight() {
		return height;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {}

}
