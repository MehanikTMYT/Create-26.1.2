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
 * Client half of {@link LayeredArmorItem}.
 *
 * <p>PORT(26.1): the interface is implemented by items (common code); its static layer location (a client type) and
 * the client-only render body made the item classes fail to load on a dedicated server.
 */
public final class LayeredArmorRenderer {
	public static final ModelLayerLocation INNER_CHEST_LAYER = new ModelLayerLocation(Create.asResource("layered_armor"), "inner_chest");

	private LayeredArmorRenderer() {
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static boolean render(LayeredArmorItem item, HumanoidArmorLayer<?, ?, ?> layer, PoseStack poseStack, SubmitNodeCollector collector,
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


	public static LayerDefinition createInnerChestLayer() {
		MeshDefinition mesh = HumanoidModel.createMesh(net.minecraft.client.model.geom.LayerDefinitions.INNER_ARMOR_DEFORMATION, 0);
		mesh.getRoot()
			.retainExactParts(Set.of("body", "left_arm", "right_arm"));
		return LayerDefinition.create(mesh, 64, 32);
	}

	public static void bakeInnerModel(EntityModelSet models) {
		InnerModel.model = new HumanoidModel<>(models.bakeLayer(INNER_CHEST_LAYER));
	}

	static final class InnerModel {
		private static @Nullable HumanoidModel<HumanoidRenderState> model;

		private InnerModel() {
		}
	}
}
