package com.simibubi.create.foundation.mixin.client;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.foundation.render.ExtractingRenderLayer;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Gives {@link ExtractingRenderLayer} a place to run; see that interface for why one is needed.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

	@Shadow
	@Final
	protected List<RenderLayer> layers;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void create$extractLayers(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
		for (RenderLayer layer : layers) {
			if (layer instanceof ExtractingRenderLayer extracting) {
				@SuppressWarnings("unchecked")
				ExtractingRenderLayer<LivingEntityRenderState> typed = extracting;
				typed.extractForLayer(entity, state, partialTick);
			}
		}
	}
}
