package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * {@code addLayer} is {@code protected final}; Create attaches layers (hats, backtanks, goggles) to
 * renderers it does not own and is not a subtype of, so it cannot call it directly.
 */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererAccessor {
	@Invoker("addLayer")
	@SuppressWarnings("rawtypes")
	boolean create$callAddLayer(RenderLayer layer);
}
