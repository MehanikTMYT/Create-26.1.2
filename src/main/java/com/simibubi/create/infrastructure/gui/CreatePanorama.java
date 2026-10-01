package com.simibubi.create.infrastructure.gui;

import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.resources.Identifier;

/**
 * Create's title-screen panorama.
 *
 * <p>PORT(26.1): screens no longer draw the panorama; they only extract its spin, and the GUI renderer draws one
 * hard-wired vanilla cube map before the GUI. A screen that wants Create's panorama {@link #request() requests} it
 * while extracting, and {@code GuiRendererMixin} draws this cube map in the vanilla one's place for that frame
 * (same projection, same spin).
 */
public final class CreatePanorama {

	private static final Identifier LOCATION = Create.asResource("textures/gui/title/background/panorama");
	private static CubeMap cubeMap;
	private static boolean requested;

	private CreatePanorama() {}

	/** Use Create's panorama instead of vanilla's for the frame being extracted. */
	public static void request() {
		requested = true;
	}

	/**
	 * The cube map to draw this frame instead of vanilla's, or {@code null}. Clears the request, so the panorama
	 * reverts as soon as no screen asks for it.
	 */
	public static CubeMap consume() {
		if (!requested)
			return null;
		requested = false;
		if (cubeMap == null) {
			// Registered once; the texture manager reloads it with the other textures afterwards.
			Minecraft.getInstance()
				.getTextureManager()
				.registerAndLoad(LOCATION, new CubeMapTexture(LOCATION));
			cubeMap = new CubeMap(LOCATION);
		}
		return cubeMap;
	}
}
