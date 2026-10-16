package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import net.minecraft.world.entity.player.Player;
import com.simibubi.create.AllItems;
import com.simibubi.create.Create;

import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;

@EventBusSubscriber(value = Dist.CLIENT)
public class NetheriteBacktankFirstPersonRenderer {

	private static final Identifier BACKTANK_ARMOR_LOCATION =
		Create.asResource("textures/models/armor/netherite_diving_arm.png");

	private static boolean rendererActive = false;

	public static void clientTick() {
		Minecraft mc = Minecraft.getInstance();
		rendererActive =
			mc.player != null && AllItems.NETHERITE_BACKTANK.isIn(mc.player.getItemBySlot(EquipmentSlot.CHEST));
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onRenderPlayerHand(RenderArmEvent event) {
		if (!rendererActive)
			return;

		Minecraft mc = Minecraft.getInstance();
		Player player = CreateClientAccess.player();
		if (!(mc.getEntityRenderDispatcher()
			.getRenderer(player) instanceof AvatarRenderer<?> renderer))
			return;

		// PORT(26.1): sleeves are children of the arms now, and the first-person hand is posed with
		// resetPose + a fixed zRot rather than setupAnim (see AvatarRenderer#renderHand). The sleeve is drawn
		// under its arm's transform, which is where 1.21.1 placed it by copying the arm pose onto it.
		PlayerModel model = renderer.getModel();
		boolean left = event.getArm() == HumanoidArm.LEFT;
		ModelPart arm = left ? model.leftArm : model.rightArm;
		ModelPart sleeve = left ? model.leftSleeve : model.rightSleeve;
		arm.resetPose();
		arm.xRot = 0.0F;
		arm.zRot = left ? -0.1F : 0.1F;
		sleeve.visible = true;

		PoseStack ms = event.getPoseStack();
		ms.pushPose();
		arm.translateAndRotate(ms);
		event.getSubmitNodeCollector()
			.submitModelPart(sleeve, ms, RenderTypes.entitySolid(BACKTANK_ARMOR_LOCATION), LightCoordsUtil.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, null);
		ms.popPose();
		event.setCanceled(true);
	}

}
