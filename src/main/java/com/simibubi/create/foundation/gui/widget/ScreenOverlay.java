package com.simibubi.create.foundation.gui.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A set of widgets that are offset on the Z axis, allowing them to render above/below other "layers".
 */
public class ScreenOverlay extends CompositeWidget {
	public final int zOffset;

	public ScreenOverlay(int zOffset) {
		this.zOffset = zOffset;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		// 26.1's GUI transform is 2D, so there is no Z to offset by; layering is expressed with
		// strata instead. Opening a new stratum puts everything below on top of what came before,
		// which is what the offset was for. Strata are monotonic, so unlike the old Z push this
		// does not fall back afterwards: anything the screen draws after the overlay now shares
		// the raised stratum instead of staying beneath it.
		graphics.nextStratum();
		super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
	}
}
