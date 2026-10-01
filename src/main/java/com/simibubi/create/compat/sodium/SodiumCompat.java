package com.simibubi.create.compat.sodium;

import com.simibubi.create.Create;

import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.data.AtlasIds;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Fixes the Mechanical Saw's sprite and Factory Gauge's sprite
 */
public class SodiumCompat {
	public static final Identifier SAW_TEXTURE = Create.asResource("block/saw_reversed");
	public static final Identifier FACTORY_PANEL_TEXTURE = Create.asResource("block/factory_panel_connections_animated");

	public static void init(IEventBus neoEventBus) {
		Minecraft mc = Minecraft.getInstance();
		// PORT(26.1): render stages are event subclasses; entities are "features" now (AFTER_ENTITIES ->
		// AfterOpaqueFeatures). The block atlas is reached through the atlas manager.
		neoEventBus.addListener((RenderLevelStageEvent.AfterOpaqueFeatures event) -> {
			TextureAtlas atlas = mc.getAtlasManager()
				.getAtlasOrThrow(AtlasIds.BLOCKS);
			SpriteUtil.INSTANCE.markSpriteActive(atlas.getSprite(SAW_TEXTURE));
			SpriteUtil.INSTANCE.markSpriteActive(atlas.getSprite(FACTORY_PANEL_TEXTURE));
		});
	}
}
