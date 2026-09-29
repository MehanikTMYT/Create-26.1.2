package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.simibubi.create.foundation.gui.WindowLayout;

/**
 * Freezes Create's GUI window placement across the 26.1 screen-pipeline migration.
 *
 * <p>Until 26.1 this arithmetic lived in Catnip's {@code AbstractSimiScreen}, which no longer
 * carries it; Create owns it now. The numbers below are the ones the old expression produced -
 * {@code (screen - window) / 2 + offset} - at representative gui-scaled sizes. They are asserted as
 * literals on purpose: re-deriving them from the same formula would prove nothing.
 *
 * <p>Compilation cannot show that a screen still lands where it used to. This can.
 */
class WindowLayoutTest {

	// 1920x1080 at gui scale 4 -> 480x270 gui-scaled.
	private static final int W_1080P = 480;
	private static final int H_1080P = 270;

	// 1280x720 at gui scale 3 -> 426x240 gui-scaled (truncating, as the window does).
	private static final int W_720P = 426;
	private static final int H_720P = 240;

	@Test
	void centresAVanillaSizedWindow() {
		// 176x166 is vanilla's default container size and Create's most common window.
		assertEquals(152, WindowLayout.origin(W_1080P, 176));
		assertEquals(52, WindowLayout.origin(H_1080P, 166));

		assertEquals(125, WindowLayout.origin(W_720P, 176));
		assertEquals(37, WindowLayout.origin(H_720P, 166));
	}

	@Test
	void appliesTheOffsetAfterCentring() {
		// SequencedGearshiftScreen: setWindowOffset(-20, 0) on a 176-wide window.
		assertEquals(132, WindowLayout.origin(W_1080P, 176, -20));
		assertEquals(52, WindowLayout.origin(H_1080P, 166, 0));

		// SchematicannonScreen: setWindowOffset(-11, 0); SchematicTableScreen: (-11, 8).
		assertEquals(141, WindowLayout.origin(W_1080P, 176, -11));
		assertEquals(60, WindowLayout.origin(H_1080P, 166, 8));
	}

	@Test
	void offsetIsAPlainTranslationOfTheCentredOrigin() {
		for (int offset : new int[] { -20, -11, -6, 0, 1, 8 }) {
			assertEquals(WindowLayout.origin(W_1080P, 176) + offset, WindowLayout.origin(W_1080P, 176, offset));
			assertEquals(WindowLayout.origin(H_720P, 166) + offset, WindowLayout.origin(H_720P, 166, offset));
		}
	}

	@Test
	void oddDimensionsTruncateTowardsZero() {
		// An odd leftover pixel goes to the right/bottom: 481 - 176 = 305, 305 / 2 == 152.
		assertEquals(152, WindowLayout.origin(481, 176));
		assertEquals(152, WindowLayout.origin(480, 176));

		// StockKeeperRequestScreen is 226 wide; 427 - 226 = 201, 201 / 2 == 100.
		assertEquals(100, WindowLayout.origin(427, 226));
	}

	@Test
	void windowWiderThanTheScreenOverhangsLeftByOne() {
		// 200 - 226 = -26 -> -13: symmetric.
		assertEquals(-13, WindowLayout.origin(200, 226));
		// 201 - 226 = -25; Java truncates toward zero, so -12, not -13. The historical expression
		// did the same, and the window sticks out one pixel further on the right than on the left.
		assertEquals(-12, WindowLayout.origin(201, 226));
	}

	@Test
	void stockKeeperRequestHeightFitsTheScreen() {
		// The request screen picks its height from the gui-scaled screen height minus 10, snapped
		// down to a whole number of body rows, then centres on what it actually draws.
		int header = 33;
		int footer = 45;
		int body = 18;

		for (int screenHeight : new int[] { H_1080P, H_720P, 240, 271 }) {
			int fitted = screenHeight - 10;
			fitted -= Math.floorMod(fitted - header - footer, body);
			fitted = Math.min(fitted, header + footer + body * 17);

			int top = WindowLayout.origin(screenHeight, fitted);
			assertEquals(screenHeight - fitted - top, top + ((screenHeight - fitted) % 2 == 0 ? 0 : 1),
				"window must stay centred at screen height " + screenHeight);
		}
	}

}
