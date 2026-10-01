package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;

// PORT(26.1): the inner/outer model pair, the static texture cache and setPartVisibility are gone; the
// layer now holds one pre-cut model per slot and draws through an EquipmentLayerRenderer.
@Mixin(HumanoidArmorLayer.class)
public interface HumanoidArmorLayerAccessor {
	@Accessor("modelSet")
	ArmorModelSet<?> create$getModelSet();

	@Accessor("equipmentRenderer")
	EquipmentLayerRenderer create$getEquipmentRenderer();
}
