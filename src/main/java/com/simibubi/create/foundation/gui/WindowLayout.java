package com.simibubi.create.foundation.gui;

/**
 * The window placement arithmetic shared by Create's two screen bases.
 *
 * <p>Both {@link AbstractSimiWindowScreen} and
 * {@link com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen} place a fixed-size
 * window by centring it in the screen and then displacing it by an offset. Vanilla's
 * {@code AbstractContainerScreen#init} computes the centred half itself, so the container base only
 * adds the offset; this class is what the menu-less base uses, and it exists as plain arithmetic so
 * the layout can be frozen in a test without a Minecraft client.
 *
 * <p>Nothing here rounds differently from the expression it replaced: the division truncates toward
 * zero, which for a window wider than the screen biases the overhang to the left/top by one pixel.
 * That is the historical behaviour and is preserved deliberately.
 */
public final class WindowLayout {

	private WindowLayout() {}

	/**
	 * @param screenSize the gui-scaled screen width or height
	 * @param windowSize the window's width or height
	 * @param offset     the window's x or y offset
	 * @return the window's left or top coordinate
	 */
	public static int origin(int screenSize, int windowSize, int offset) {
		return (screenSize - windowSize) / 2 + offset;
	}

	/** Centred placement with no offset - what vanilla's container screens compute for themselves. */
	public static int origin(int screenSize, int windowSize) {
		return origin(screenSize, windowSize, 0);
	}

}
