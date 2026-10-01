package com.simibubi.create.foundation.item;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Lets an armor item take over its own piece in {@link HumanoidArmorLayer} (see HumanoidArmorLayerMixin).
 *
 * <p>PORT(26.1): the piece is drawn from the extracted render state and submitted, not rendered into a
 * buffer source; there is no entity any more. Return {@code false} to let vanilla draw it instead.
 */
public interface CustomRenderedArmorItem {
	@OnlyIn(Dist.CLIENT)
	boolean renderArmorPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector,
		ItemStack stack, EquipmentSlot slot, int light, HumanoidRenderState state);
}
