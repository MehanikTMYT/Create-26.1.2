package com.simibubi.create.content.equipment.zapper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.CreateClient;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;

public abstract class ZapperItemRenderer extends CustomRenderedItemModelRenderer {

	@Override
	protected void render(ItemStack stack, ItemDisplayContext displayContext, PartialItemModelRenderer renderer,
		PoseStack ms, int light, int overlay) {
		// Block indicator
		if (displayContext == ItemDisplayContext.GUI && stack.has(AllDataComponents.SHAPER_BLOCK_USED))
			renderBlockUsed(stack, renderer, ms);
	}

	/**
	 * The little preview of the block the zapper will place.
	 *
	 * <p>It used to be drawn by handing the item renderer a {@code BakedModel} fetched from
	 * {@code BlockRenderDispatcher#getBlockModel}. Both are gone: there is no block render dispatcher
	 * in 26.1, and no overload that takes a model to draw an item with. The two cases the old code
	 * distinguished survive as the two things it was really asking for - the state's own shape, or the
	 * block's inventory icon - and each now has a direct route.
	 *
	 * <p>The fence case is the reason the distinction exists at all: a {@link CrossCollisionBlock}
	 * state with no connections is a bare post, so the icon is the honest preview.
	 */
	private void renderBlockUsed(ItemStack stack, PartialItemModelRenderer renderer, PoseStack ms) {
		BlockState state = stack.get(AllDataComponents.SHAPER_BLOCK_USED);

		ms.pushPose();
		ms.translate(-0.3F, -0.45F, -0.0F);
		ms.scale(0.25F, 0.25F, 0.25F);

		if (state.getBlock() instanceof CrossCollisionBlock)
			renderer.renderItem(new ItemStack(state.getBlock()), ItemDisplayContext.NONE);
		else
			renderer.renderBlock(state);

		ms.popPose();
	}

	protected float getAnimationProgress(float pt, boolean leftHanded, boolean mainHand) {
		float animation = CreateClient.ZAPPER_RENDER_HANDLER.getAnimation(mainHand ^ leftHanded, pt);
		return Mth.clamp(animation * 5, 0, 1);
	}

}
