package com.simibubi.create.compat.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.Create;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

@OnlyIn(Dist.CLIENT)
public class GogglesCurioRenderer implements ICurioRenderer {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(Create.asResource("goggles"), "goggles");

	// An otherwise-empty head bone, used only so setupHumanoidAnimations gives us its rotated/offset
	// pose to attach the item render to - the goggles themselves are the ItemStack below, not this model.
	private final HumanoidModel<HumanoidRenderState> model;

	public GogglesCurioRenderer(ModelPart part) {
		this.model = new HumanoidModel<>(part);
	}

	@Override
	public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(ItemStack stack, SlotContext slotContext,
		PoseStack matrixStack, SubmitNodeCollector submitNodeCollector, int light, S renderState, RenderLayerParent<S, M> renderLayerParent,
		EntityRendererProvider.Context context, float yRotation, float xRotation) {
		ICurioRenderer.setupHumanoidAnimations(model, renderState);

		// Translate and rotate with our head
		matrixStack.pushPose();
		matrixStack.translate(model.head.x / 16.0, model.head.y / 16.0, model.head.z / 16.0);
		matrixStack.mulPose(Axis.ZP.rotation(model.head.zRot));
		matrixStack.mulPose(Axis.YP.rotation(model.head.yRot));
		matrixStack.mulPose(Axis.XP.rotation(model.head.xRot));

		// Translate and scale to our head
		matrixStack.translate(0, -0.25, 0);
		matrixStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
		matrixStack.scale(0.625f, 0.625f, 0.625f);

		if (!slotContext.entity().getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
			matrixStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
			matrixStack.translate(0, -0.25, 0);
		}

		// Render
		ItemStackRenderState itemRenderState = new ItemStackRenderState();
		context.getItemModelResolver()
			.updateForLiving(itemRenderState, stack, ItemDisplayContext.HEAD, slotContext.entity());
		itemRenderState.submit(matrixStack, submitNodeCollector, light, OverlayTexture.NO_OVERLAY, renderState.outlineColor);
		matrixStack.popPose();
	}

	public static MeshDefinition mesh() {
		CubeListBuilder builder = new CubeListBuilder();
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
		mesh.getRoot()
			.addOrReplaceChild("head", builder, PartPose.ZERO);
		return mesh;
	}
}
