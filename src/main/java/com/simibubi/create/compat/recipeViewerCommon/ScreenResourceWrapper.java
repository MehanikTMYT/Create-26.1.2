package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ScreenResourceWrapper implements GuiDrawable {

	private AllGuiTextures resource;

	public ScreenResourceWrapper(AllGuiTextures resource) {
		this.resource = resource;
	}

	@Override
	public int getWidth() {
		return resource.getWidth();
	}

	@Override
	public int getHeight() {
		return resource.getHeight();
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
		resource.render(graphics, xOffset, yOffset);
	}

}
