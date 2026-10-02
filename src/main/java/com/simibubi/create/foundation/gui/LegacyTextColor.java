package com.simibubi.create.foundation.gui;

/**
 * Text colours as Create writes them: mostly {@code 0xRRGGBB} without an alpha byte.
 *
 * <p>PORT(26.1): 1.21's {@code Font#adjustColor} made any colour whose alpha bits were (almost) unset fully opaque, so
 * {@code 0x404040} drew as opaque grey. 26.1 dropped that: {@code GuiGraphicsExtractor#text} skips text whose alpha is
 * 0 and the font renders such colours transparent. Create's text calls pass their colours through {@link #adjust} to
 * keep the 1.21 meaning; colours that carry an alpha keep it.
 */
public final class LegacyTextColor {
	private LegacyTextColor() {}

	/** 1.21's {@code Font.adjustColor}: opaque when the top six alpha bits are unset, otherwise unchanged. */
	public static int adjust(int color) {
		return (color & 0xFC000000) == 0 ? color | 0xFF000000 : color;
	}
}
