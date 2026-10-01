package com.simibubi.create.compat.trainmap;

import net.minecraft.util.ARGB;
import com.simibubi.create.Create;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashSet;
import java.util.Set;


import com.mojang.blaze3d.platform.NativeImage;
import com.simibubi.create.infrastructure.config.CClient;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.createmod.catnip.api.data.Couple;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public class TrainMapRenderer implements AutoCloseable {

	public static final TrainMapRenderer INSTANCE = new TrainMapRenderer();
	public static final int WIDTH = 128, HEIGHT = 128;
	private Object2ObjectMap<Couple<Integer>, TrainMapInstance> maps = new Object2ObjectOpenHashMap<>();

	public int trackingVersion;
	public ResourceKey<Level> trackingDim;
	public CClient.TrainMapTheme trackingTheme;

	//

	private TrainMapInstance previouslyAccessed;

	public void startDrawing() {
		previouslyAccessed = null;
		maps.values()
			.forEach(tmi -> {
				tmi.getImage()
					.fillRect(0, 0, WIDTH, HEIGHT, 0);
				tmi.untouched = true;
			});
	}

	public Object2ObjectMap<Couple<Integer>, TrainMapInstance> getMaps() {
		return maps;
	}

	public void setPixel(int xCoord, int zCoord, int color) {
		TrainMapInstance instance = getOrCreateAt(xCoord, zCoord);
		xCoord = Mth.positiveModulo(xCoord, WIDTH);
		zCoord = Mth.positiveModulo(zCoord, HEIGHT);
		instance.getImage()
			.setPixelABGR(xCoord, zCoord, color);
	}

	public int getPixel(int xCoord, int zCoord) {
		Couple<Integer> sectionKey = toSectionKey(xCoord, zCoord);
		if (!maps.containsKey(sectionKey))
			return 0;

		TrainMapInstance instance = getOrCreateAt(xCoord, zCoord);
		xCoord = Mth.positiveModulo(xCoord, WIDTH);
		zCoord = Mth.positiveModulo(zCoord, HEIGHT);
		return ARGB.toABGR(instance.getImage()
			.getPixel(xCoord, zCoord));
	}

	public void setPixels(int xCoordFrom, int zCoordFrom, int xCoordTo, int zCoordTo, int color) {
		for (int x = Math.min(xCoordFrom, xCoordTo); x <= Math.max(xCoordFrom, xCoordTo); x++)
			for (int z = Math.min(zCoordFrom, zCoordTo); z <= Math.max(zCoordFrom, zCoordTo); z++)
				setPixel(x, z, color);
	}

	public void blendPixel(int xCoord, int zCoord, int color, int alpha) {
		TrainMapInstance instance = getOrCreateAt(xCoord, zCoord);
		xCoord = Mth.positiveModulo(xCoord, WIDTH);
		zCoord = Mth.positiveModulo(zCoord, HEIGHT);
		blendPixelABGR(instance.getImage(), xCoord, zCoord, ((alpha << 24) | (color & 0xFFFFFF)));
	}

	/**
	 * PORT(26.1): NativeImage lost blendPixel, and its pixel accessors became ARGB. The map's colours have
	 * always been raw ABGR words (1.21's setPixelRGBA/getPixelRGBA wrote and read memory as-is), so this keeps
	 * them raw (setPixelABGR, and getPixel converted back) and blends exactly as 1.21's blendPixel did,
	 * including its alpha formula (a*a + dstA*(1-a)).
	 */
	private static void blendPixelABGR(NativeImage image, int x, int y, int abgr) {
		int dst = ARGB.toABGR(image.getPixel(x, y));
		float a = (abgr >>> 24 & 0xFF) / 255f;
		float inv = 1 - a;
		int outA = channel(a * a + (dst >>> 24 & 0xFF) / 255f * inv);
		int out2 = channel((abgr >> 16 & 0xFF) / 255f * a + (dst >> 16 & 0xFF) / 255f * inv);
		int out1 = channel((abgr >> 8 & 0xFF) / 255f * a + (dst >> 8 & 0xFF) / 255f * inv);
		int out0 = channel((abgr & 0xFF) / 255f * a + (dst & 0xFF) / 255f * inv);
		image.setPixelABGR(x, y, outA << 24 | out2 << 16 | out1 << 8 | out0);
	}

	private static int channel(float value) {
		return (int) (Mth.clamp(value, 0, 1) * 255);
	}

	public void blendPixels(int xCoordFrom, int zCoordFrom, int xCoordTo, int zCoordTo, int color, int alpha) {
		for (int x = Math.min(xCoordFrom, xCoordTo); x <= Math.max(xCoordFrom, xCoordTo); x++)
			for (int z = Math.min(zCoordFrom, zCoordTo); z <= Math.max(zCoordFrom, zCoordTo); z++)
				blendPixel(x, z, color, alpha);
	}

	public void finishDrawing() {
		previouslyAccessed = null;
		Set<Couple<Integer>> stale = new HashSet<>();

		maps.forEach((key, tmi) -> {
			if (!tmi.untouched)
				return;
			tmi.close();
			stale.add(key);
		});

		stale.forEach(key -> {
			TrainMapInstance tmi = maps.remove(key);
			if (tmi != null)
				tmi.close();
		});
	}

	public boolean is(int x, int z, int color) {
		return (getPixel(x, z) & 0xFFFFFF) == (color & 0xFFFFFF);
	}

	public boolean isEmpty(int x, int z) {
		return getPixel(x, z) == 0;
	}

	public int alphaAt(int x, int z) {
		int pixel = getPixel(x, z);
		return ((pixel & 0xFFFFFF) != 0) ? ((pixel >>> 24) & 0xFF) : 0;
	}

	//

	public void render(GuiGraphicsExtractor graphics, boolean linearFiltering, Rect2i bounds) {
		maps.forEach((key, tmi) -> {
			if (tmi.canBeSkipped(bounds))
				return;
			tmi.draw(graphics, key.getFirst() * WIDTH, key.getSecond() * HEIGHT, linearFiltering);
		});
	}

	public TrainMapInstance getOrCreateAt(int xCoord, int zCoord) {
		Couple<Integer> sectionKey = toSectionKey(xCoord, zCoord);
		if (previouslyAccessed != null && previouslyAccessed.sectionKey.equals(sectionKey))
			return previouslyAccessed;
		return maps.compute(sectionKey, (key, instance) -> instance == null ? new TrainMapInstance(key) : instance);
	}

	public Couple<Integer> toSectionKey(int xCoord, int zCoord) {
		return Couple.create(Mth.floor(xCoord / (float) WIDTH), Mth.floor(zCoord / (float) HEIGHT));
	}

	public void resetData() {
		for (TrainMapInstance instance : maps.values())
			instance.close();
		maps.clear();
	}

	public void close() {
		this.resetData();
	}

	public class TrainMapInstance implements AutoCloseable {

		private DynamicTexture texture;
		private boolean requiresUpload;
		private Rect2i bounds;

		private boolean untouched;
		private Couple<Integer> sectionKey;

		public Identifier location;

		public TrainMapInstance(Couple<Integer> sectionKey) {
			TextureManager textureManager = Minecraft.getInstance()
				.getTextureManager();

			this.sectionKey = sectionKey;
			untouched = false;
			requiresUpload = true;
			String name = "trainmap/" + sectionKey.getFirst() + "_" + sectionKey.getSecond();
			texture = new DynamicTexture(() -> "Create train map " + name, WIDTH, HEIGHT, true);
			// PORT(26.1): dynamic textures are registered under an id the caller picks.
			location = Create.asResource(name);
			textureManager.register(location, texture);
			bounds = new Rect2i(sectionKey.getFirst() * WIDTH, sectionKey.getSecond() * HEIGHT, WIDTH, HEIGHT);
		}

		public boolean canBeSkipped(Rect2i bounds) {
			return bounds.getX() + bounds.getWidth() < this.bounds.getX()
				|| this.bounds.getX() + this.bounds.getWidth() < bounds.getX()
				|| bounds.getY() + bounds.getHeight() < this.bounds.getY()
				|| this.bounds.getY() + this.bounds.getHeight() < bounds.getY();
		}

		public NativeImage getImage() {
			untouched = false;
			requiresUpload = true;
			return texture.getPixels();
		}

		/**
		 * PORT(26.1): the GUI draws textured quads itself now, so the section is a plain blit of the dynamic
		 * texture (GUI_TEXTURED, alpha-blended as the old text-style pipeline was) with the same clamp-to-edge
		 * linear/nearest sampler choice; it lands in GUI order, under the stations and trains drawn after it.
		 */
		public void draw(GuiGraphicsExtractor graphics, int x, int y, boolean linearFiltering) {
			if (texture.getPixels() == null)
				return;

			if (requiresUpload) {
				texture.upload();
				requiresUpload = false;
			}

			graphics.blit(texture.getTextureView(), RenderSystem.getSamplerCache()
				.getClampToEdge(linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST), x, y, x + WIDTH, y + HEIGHT, 0, 1, 0,
				1);
		}

		public void close() {
			texture.close();
		}

	}
}
