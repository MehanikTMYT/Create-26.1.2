package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.infrastructure.gui.CreatePanorama;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.CubeMap;

// PORT(26.1): the GUI renderer owns the only panorama cube map; Create's menu swaps in its own for the frame.
@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/CubeMap;render(FF)V"))
	private void create$renderCreatePanorama(CubeMap vanilla, float rotX, float rotY, Operation<Void> original) {
		CubeMap create = CreatePanorama.consume();
		original.call(create != null ? create : vanilla, rotX, rotY);
	}
}
