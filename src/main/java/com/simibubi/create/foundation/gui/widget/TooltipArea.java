package com.simibubi.create.foundation.gui.widget;

import java.util.List;

import net.createmod.catnip.api.client.gui.widget.AbstractSimiWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class TooltipArea extends AbstractSimiWidget {

	public TooltipArea(int x, int y, int width, int height) {
		super(x, y, width, height);
	}

	// Draws nothing: the area only exists to own a tooltip. AbstractWidget sets isHovered before
	// extraction and AbstractSimiWidget submits the tooltip from it, so the hover test this used to
	// perform by hand is now the base class's - and scissor-aware on top of that.
	@Override
	protected void doRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
	}

	public TooltipArea withTooltip(List<Component> tooltip) {
		this.toolTip = tooltip;
		return this;
	}

}
