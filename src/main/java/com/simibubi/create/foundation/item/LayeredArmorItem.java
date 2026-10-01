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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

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
	ModelLayerLocation INNER_CHEST_LAYER = new ModelLayerLocation(Create.asResource("layered_armor"), "inner_chest");

	@OnlyIn(Dist.CLIENT)
	@SuppressWarnings({"unchecked", "rawtypes"})
	@Override
	default boolean renderArmorPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector,
		ItemStack stack, EquipmentSlot slot, int light, HumanoidRenderState state) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		HumanoidModel<HumanoidRenderState> innerModel = InnerModel.model;
		if (state.isBaby || slot != EquipmentSlot.CHEST || innerModel == null || equippable == null
			|| equippable.slot() != slot || equippable.assetId().isEmpty())
			return false;

		HumanoidArmorLayerAccessor accessor = (HumanoidArmorLayerAccessor) layer;
		EquipmentLayerRenderer equipmentRenderer = accessor.create$getEquipmentRenderer();
		Model outerModel = (Model) accessor.create$getModelSet().get(slot);

		equipmentRenderer.renderLayers(EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS, equippable.assetId().get(),
			innerModel, state, stack, poseStack, collector, light, state.outlineColor);
		equipmentRenderer.renderLayers(EquipmentClientInfo.LayerType.HUMANOID, equippable.assetId().get(),
			outerModel, state, stack, poseStack, collector, light, state.outlineColor);
		return true;
	}

	@OnlyIn(Dist.CLIENT)
	static LayerDefinition createInnerChestLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(net.minecraft.client.model.geom.LayerDefinitions.INNER_ARMOR_DEFORMATION, 0);
		mesh.getRoot()
			.retainExactParts(Set.of("body", "left_arm", "right_arm"));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@OnlyIn(Dist.CLIENT)
	static void bakeInnerModel(EntityModelSet models) {
		InnerModel.model = new HumanoidModel<>(models.bakeLayer(INNER_CHEST_LAYER));
	}

	@OnlyIn(Dist.CLIENT)
	final class InnerModel {
		private static @Nullable HumanoidModel<HumanoidRenderState> model;

		private InnerModel() {
		}
	}
}
