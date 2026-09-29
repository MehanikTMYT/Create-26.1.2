package com.simibubi.create.foundation.gui.widget;

import com.simibubi.create.AllKeys;
import com.simibubi.create.foundation.gui.AllGuiTextures;

import net.createmod.catnip.api.client.gui.element.ScreenElement;
import net.createmod.catnip.api.client.gui.widget.AbstractSimiWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class IconButton extends AbstractSimiWidget {

	protected ScreenElement icon;

	public boolean green;

	public IconButton(int x, int y, ScreenElement icon) {
		this(x, y, 18, 18, icon);
	}

	public IconButton(int x, int y, int w, int h, ScreenElement icon) {
		super(x, y, w, h);
		this.icon = icon;
	}

	@Override
	public void doRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		if (visible) {
			// isHovered is set by AbstractWidget before this runs, and since 26.1 it also respects
			// the scissor stack, so the hand-rolled rectangle test it used to need is gone.
			AllGuiTextures button = !active ? AllGuiTextures.BUTTON_DISABLED
				: isHovered && AllKeys.isMouseButtonDown(0) ? AllGuiTextures.BUTTON_DOWN
					: isHovered ? AllGuiTextures.BUTTON_HOVER
						: green ? AllGuiTextures.BUTTON_GREEN : AllGuiTextures.BUTTON;

			drawBg(graphics, button);
			icon.render(graphics, getX() + 1, getY() + 1);
		}
	}

	protected void drawBg(GuiGraphicsExtractor graphics, AllGuiTextures button) {
		button.render(graphics, getX(), getY());
	}

	public void setToolTip(Component text) {
		toolTip.clear();
		toolTip.add(text);
	}

	public void setIcon(ScreenElement icon) {
		this.icon = icon;
	}
}
