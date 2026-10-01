package com.simibubi.create.foundation.render;

import java.util.function.Consumer;

import com.simibubi.create.foundation.mixin.accessor.LivingEntityRendererAccessor;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Attaches Create layers to renderers it does not own.
 *
 * <p>PORT(26.1): player rendering moved to {@code AvatarRenderer}s held outside the per-type renderer map
 * ({@code getSkinMap()} is gone), and mannequins got their own set. {@link EntityRenderersEvent.AddLayers} hands
 * out all three, freshly built, which is safer than reading {@code EntityRenderDispatcher}'s fields while it is
 * still reloading.
 */
public final class LivingRendererLayers {

	private LivingRendererLayers() {
	}

	public static void forEach(EntityRenderersEvent.AddLayers event, Consumer<LivingEntityRenderer<?, ?, ?>> action) {
		for (PlayerModelType skin : event.getSkins()) {
			visit(event.getPlayerRenderer(skin), action);
			visit(event.getMannequinRenderer(skin), action);
		}
		for (EntityType<?> type : event.getEntityTypes())
			visit(event.getRenderer(type), action);
	}

	private static void visit(EntityRenderer<?, ?> renderer, Consumer<LivingEntityRenderer<?, ?, ?>> action) {
		if (renderer instanceof LivingEntityRenderer<?, ?, ?> living)
			action.accept(living);
	}

	/** {@code addLayer} is {@code protected final}. */
	@SuppressWarnings("rawtypes")
	public static void add(LivingEntityRenderer<?, ?, ?> renderer, RenderLayer layer) {
		((LivingEntityRendererAccessor) renderer).create$callAddLayer(layer);
	}
}
