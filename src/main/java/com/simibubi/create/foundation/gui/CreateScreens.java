package com.simibubi.create.foundation.gui;

import java.util.function.Supplier;

import net.createmod.catnip.api.client.gui.ScreenOpener;
import net.minecraft.client.gui.screens.Screen;

/**
 * Client-only: opens a screen built by a factory.
 *
 * <p>PORT(26.1): {@code @OnlyIn} no longer strips members, and {@code ScreenOpener.open(new SomeScreen(...))} inside a
 * block/item class makes the verifier check {@code SomeScreen <: Screen} - loading client classes when the common
 * class is linked on a dedicated server. Call sites pass {@code () -> new SomeScreen(...)} instead: the lambda's
 * synthetic method returns {@code Object}, so nothing client-side is resolved until this runs on the client.
 */
public final class CreateScreens {
	private CreateScreens() {
	}

	public static void open(Supplier<?> factory) {
		ScreenOpener.open((Screen) factory.get());
	}
}
