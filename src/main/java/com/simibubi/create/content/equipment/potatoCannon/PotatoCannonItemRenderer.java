package com.simibubi.create.content.equipment.potatoCannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllItems;
import com.simibubi.create.Create;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem.Ammo;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.IItemDecorator;
import org.joml.Matrix3x2fStack;

public class PotatoCannonItemRenderer extends CustomRenderedItemModelRenderer {
	public static final IItemDecorator DECORATOR = (guiGraphics, font, stack, xOffset, yOffset) -> {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return false;
		}

		Ammo ammo = PotatoCannonItem.getAmmo(player, stack);
		if (ammo == null || AllItems.POTATO_CANNON.is(ammo.stack())) {
			return false;
		}

		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		poseStack.translate(xOffset, yOffset + 8);
		poseStack.scale(.5f, .5f);
		guiGraphics.item(ammo.stack(), 0, 0);
		poseStack.popMatrix();
		return false;
	};

	protected static final PartialModel COG = PartialModel.of(Create.asResource("item/potato_cannon/cog"));

	@Override
	protected void render(ItemStack stack, ItemDisplayContext transformType, PartialItemModelRenderer renderer,
						  PoseStack ms, int light, int overlay) {
		// The cannon body is submitted ahead of this layer by CustomRenderedItemModel.
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;

		float angle = AnimationTickHolder.getRenderTime() * -2.5f;

		if (player != null) {
			boolean inMainHand = player.getMainHandItem() == stack;
			boolean inOffHand = player.getOffhandItem() == stack;

			if (inMainHand || inOffHand) {
				boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
				float speed = CreateClient.POTATO_CANNON_RENDER_HANDLER.getAnimation(inMainHand ^ leftHanded,
					AnimationTickHolder.getPartialTicks());
				angle += 360 * Mth.clamp(speed * 5, 0, 1);
			}
		}

		angle %= 360;
		float offset = .5f / 16;

		ms.pushPose();
		ms.translate(0, offset, 0);
		ms.mulPose(Axis.ZP.rotationDegrees(angle));
		ms.translate(0, -offset, 0);
		renderer.render(COG, light);
		ms.popPose();
	}
}
