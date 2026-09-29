package com.simibubi.create.foundation.blockEntity.renderer;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * One item a block entity shows, resolved during extraction and drawn during submission.
 *
 * A dozen of Create's renderers draw an item lying on, held by, or carried through a block, and all of
 * them used to do the same three things at draw time: ask the item renderer for a baked model, look at
 * {@code isGui3d()} to decide how to sit the item, and draw it. None of that can happen during
 * submission any more, so the whole sequence lives here and only the result travels.
 *
 * {@link #blockItem} is the old {@code isGui3d()}. Both it and 26.1.2's
 * {@link ItemStackRenderState#usesBlockLight()} are the model's {@code guiLight.lightLikeBlock()}, so
 * the placements the renderers derive from it are unchanged.
 */
public class RenderedItem {

	public final ItemStackRenderState item = new ItemStackRenderState();

	/** False when there was no item to draw, which is the common case for most of these blocks. */
	public boolean present;

	/** True for items whose model stands up in the world rather than lying flat, as {@code isGui3d()} meant. */
	public boolean blockItem;

	public void clear() {
		present = false;
		blockItem = false;
		item.clear();
	}

	/** Resolves a stack against its model. Extraction only - it reads the level. */
	public void resolve(ItemModelResolver resolver, ItemStack stack, @Nullable Level level,
		ItemDisplayContext displayContext, int seed) {
		if (stack.isEmpty()) {
			clear();
			return;
		}

		resolver.updateForTopItem(item, stack, displayContext, level, null, seed);
		present = !item.isEmpty();
		blockItem = present && item.usesBlockLight();
	}

	public void submit(PoseStack ms, SubmitNodeCollector collector, int light) {
		submit(ms, collector, light, OverlayTexture.NO_OVERLAY);
	}

	public void submit(PoseStack ms, SubmitNodeCollector collector, int light, int overlay) {
		if (!present)
			return;
		item.submit(ms, collector, light, overlay, 0);
	}
}
