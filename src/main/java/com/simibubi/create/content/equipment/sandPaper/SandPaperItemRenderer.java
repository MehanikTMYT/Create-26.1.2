package com.simibubi.create.content.equipment.sandPaper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class SandPaperItemRenderer extends CustomRenderedItemModelRenderer {

	/**
	 * The sheet itself is drawn last, under the rocking transform built below, so it must not be
	 * submitted ahead of this layer.
	 */
	@Override
	public boolean rendersOriginalModel(ItemDisplayContext displayContext) {
		return false;
	}

	@Override
	protected void render(ItemStack stack, ItemDisplayContext transformType, PartialItemModelRenderer renderer,
		PoseStack ms, int light, int overlay) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		float partialTicks = AnimationTickHolder.getPartialTicks();

		boolean leftHand = transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		boolean firstPerson = leftHand || transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;

		boolean jeiMode = stack.has(AllDataComponents.SAND_PAPER_JEI);

		ms.pushPose();

		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ms.pushPose();

			if (transformType == ItemDisplayContext.GUI) {
				ms.translate(0.0F, .2f, 1.0F);
				ms.scale(.75f, .75f, .75f);
			} else {
				int modifier = leftHand ? -1 : 1;
				ms.mulPose(Axis.YP.rotationDegrees(modifier * 40));
			}

			// Reverse bobbing
			float time = (float) (!jeiMode ? player.getUseItemRemainingTicks()
					: (-AnimationTickHolder.getTicks()) % stack.getUseDuration(player)) - partialTicks + 1.0F;
			if (time / (float) stack.getUseDuration(player) < 0.8F) {
				float bobbing = -Mth.abs(Mth.cos(time / 4.0F * (float) Math.PI) * 0.1F);

				if (transformType == ItemDisplayContext.GUI)
					ms.translate(bobbing, bobbing, 0.0F);
				else
					ms.translate(0.0f, bobbing, 0.0F);
			}

			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - We call .has, toPolish won't be null
			renderer.renderItem(toPolish, ItemDisplayContext.GUI);

			ms.popPose();
		}

		if (firstPerson) {
			int itemInUseCount = player.getUseItemRemainingTicks();
			if (itemInUseCount > 0) {
				int modifier = leftHand ? -1 : 1;
				ms.translate(modifier * .5f, 0, -.25f);
				ms.mulPose(Axis.ZP.rotationDegrees(modifier * 40));
				ms.mulPose(Axis.XP.rotationDegrees(modifier * 10));
				ms.mulPose(Axis.YP.rotationDegrees(modifier * 90));
			}
		}

		renderer.renderOriginal(transformType);

		ms.popPose();
	}

}
