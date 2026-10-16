package com.simibubi.create.foundation.item;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.mixin.accessor.HumanoidArmorLayerAccessor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/**
 * An armor piece drawn with both armor textures at once: the outer ({@code _layer_1}) model as usual, plus the
 * inner ({@code _layer_2}) model cut to the same slot's parts.
 *
 * <p>PORT(26.1): vanilla no longer has an inner/outer model pair whose part visibility can be switched per slot -
 * each slot gets one pre-cut model, and the only inner-deformation model is the leggings one (body + legs, no
 * arms). The inner pass therefore uses a Create-baked inner-deformation body+arms model ({@link #INNER_CHEST_LAYER}),
 * which is what the 1.21.1 inner model with {@code setPartVisibility(CHEST)} drew. Textures still resolve through
 * the equipment pipeline: {@code HUMANOID} for the outer pass and {@code HUMANOID_LEGGINGS} for the inner one, both
 * remapped to the item's own textures by {@code BaseArmorItem.ArmorTextures}. Baby wearers fall back to vanilla's
 * single baby layer, which has no inner/outer split to reproduce.
 */
public interface LayeredArmorItem extends CustomRenderedArmorItem {
	@Override
	default boolean renderArmorPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector,
		ItemStack stack, EquipmentSlot slot, int light, HumanoidRenderState state) {
		// PORT(26.1): body lives in the client class LayeredArmorRenderer (see there).
		return LayeredArmorRenderer.render(this, layer, poseStack, collector, stack, slot, light, state);
	}
}
