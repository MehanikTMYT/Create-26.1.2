package com.simibubi.create.foundation.render;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Implemented by a {@code RenderLayer} that is attached (via {@code addLayer}) to a vanilla
 * {@code LivingEntityRenderer} Create does not own, but still needs to read something off the live
 * entity. 26.1's {@code RenderLayer.submit} only receives the already-extracted render state - there is
 * no entity reference left by the time a layer draws - and layers have no {@code extractRenderState} of
 * their own to override, since the entity renderer owns that method and Create cannot subclass a
 * renderer it merely attaches to at runtime.
 *
 * {@code LivingEntityRendererMixin} calls {@link #extractForLayer} for every attached layer that
 * implements this interface, from the tail of {@code LivingEntityRenderer.extractRenderState}, after
 * vanilla has filled in the rest of the state. Implementors that need the result at submit time should
 * key it off the state instance itself (a fresh one is allocated per entity per frame, see
 * {@code EntityRenderer.createRenderState}), e.g. in a {@code WeakHashMap}, and remove it once consumed.
 */
public interface ExtractingRenderLayer<S extends LivingEntityRenderState> {
	void extractForLayer(LivingEntity entity, S state, float partialTick);
}
