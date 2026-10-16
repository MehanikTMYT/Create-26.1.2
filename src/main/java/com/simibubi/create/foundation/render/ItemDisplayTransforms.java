package com.simibubi.create.foundation.render;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.mixin.accessor.ItemStackLayerRenderStateAccessor;
import com.simibubi.create.foundation.mixin.accessor.ItemStackRenderStateAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * PORT(26.1): {@code BakedModel} is gone, and with it {@code isGui3d()} and NeoForge's
 * {@code ClientHooks.handleCameraTransforms}. An item's display transform and lighting now live on the
 * {@link ItemStackRenderState} the item model resolver fills in.
 */
public final class ItemDisplayTransforms {

	private ItemDisplayTransforms() {
	}

	public static ItemStackRenderState resolve(ItemStack stack, ItemDisplayContext context, LivingEntity holder) {
		ItemStackRenderState state = new ItemStackRenderState();
		Minecraft.getInstance()
			.getItemModelResolver()
			.updateForLiving(state, stack, context, holder);
		return state;
	}

	/** As {@link #isBlockLit(ItemStack, ItemDisplayContext, LivingEntity)}, for a stack nobody holds. */
	public static boolean isBlockLit(ItemStack stack, ItemDisplayContext context) {
		Minecraft mc = Minecraft.getInstance();
		ItemStackRenderState state = new ItemStackRenderState();
		mc.getItemModelResolver()
			.updateForTopItem(state, stack, context, CreateClientAccess.level(), null, 0);
		return !state.isEmpty() && state.usesBlockLight();
	}

	/** What {@code BakedModel#isGui3d()} answered: block-style (side-lit) item models, as opposed to flat ones. */
	public static boolean isBlockLit(ItemStack stack, ItemDisplayContext context, LivingEntity holder) {
		ItemStackRenderState state = resolve(stack, context, holder);
		return !state.isEmpty() && state.usesBlockLight();
	}

	/** Applies the item's display transform for {@code context} to {@code ms}, left-hand mirroring included. */
	public static void apply(ItemStack stack, ItemDisplayContext context, LivingEntity holder, PoseStack ms) {
		ItemStackRenderState state = resolve(stack, context, holder);
		if (state.isEmpty())
			return;
		((ItemStackLayerRenderStateAccessor) ((ItemStackRenderStateAccessor) state).create$callFirstLayer())
			.create$getItemTransform()
			.apply(context.leftHand(), ms.last());
	}
}
