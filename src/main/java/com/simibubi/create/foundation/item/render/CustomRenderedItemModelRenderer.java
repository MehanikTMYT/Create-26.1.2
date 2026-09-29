package com.simibubi.create.foundation.item.render;

import java.util.function.Consumer;

import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Base for the items Create draws in code.
 *
 * <p>This used to be a {@code BlockEntityWithoutLevelRenderer} reached through
 * {@code IClientItemExtensions#getCustomRenderer}. Both are gone in 26.1: an item that draws itself
 * is a {@link SpecialModelRenderer} now, installed on one layer of the item's render state and
 * driven by the collector. The hook keeps the same shape - "here is the stack, the display context
 * and somewhere to draw" - but it submits work rather than writing vertices.
 *
 * <p>The stack and the display context travel in {@link Context} because {@code submit} cannot see
 * either: the render state is extracted first and drawn later, and {@code extractArgument} is handed
 * only the stack. {@link CustomRenderedItemModel} builds the context during extraction, where both
 * are in scope.
 */
public abstract class CustomRenderedItemModelRenderer
	implements SpecialModelRenderer<CustomRenderedItemModelRenderer.Context> {

	/**
	 * What a custom render needs from the item, captured at extraction time.
	 *
	 * @param stack          a copy, because the real stack may change before the frame is drawn
	 * @param displayContext which of the item's display contexts is being drawn
	 * @param originalModel  the model this renderer was wrapped around, for the few renderers that
	 *                       draw it themselves; null if something other than
	 *                       {@link CustomRenderedItemModel} installed this renderer
	 */
	public record Context(ItemStack stack, ItemDisplayContext displayContext, @Nullable ItemModel originalModel) {}

	/**
	 * Whether the item's ordinary model is submitted before this renderer's layer.
	 *
	 * <p>Most of Create's code-drawn items draw the base model first, unmoved, and then add pieces on
	 * top - so {@link CustomRenderedItemModel} delegates to it and this renderer never mentions it.
	 * Two do not: one swaps the model out entirely outside the GUI, and one draws it last, inside a
	 * transform. They answer false and call {@link PartialItemModelRenderer#renderOriginal} where they
	 * want it.
	 */
	public boolean rendersOriginalModel(ItemDisplayContext displayContext) {
		return true;
	}

	@Override
	public void submit(@Nullable Context context, PoseStack ms, SubmitNodeCollector collector, int light, int overlay,
		boolean hasFoil, int outlineColor) {
		if (context == null)
			return;

		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(ms, collector, light, overlay,
			context.stack(), context.originalModel());
		ms.pushPose();
		// The half-block shift the old renderByItem applied before handing over.
		ms.translate(0.5F, 0.5F, 0.5F);
		render(context.stack(), context.displayContext(), renderer, ms, light, overlay);
		ms.popPose();
	}

	protected abstract void render(ItemStack stack, ItemDisplayContext displayContext,
		PartialItemModelRenderer renderer, PoseStack ms, int light, int overlay);

	/**
	 * No extents are reported, which is what the pre-26.1 path effectively did - it had no notion of
	 * them. Reporting a box here would change how the item is fitted in a GUI slot, so it is left to
	 * the ordinary layers the wrapped model still contributes.
	 */
	@Override
	public void getExtents(Consumer<Vector3fc> output) {}

	/**
	 * Only reached if something other than {@link CustomRenderedItemModel} installs this renderer;
	 * Create's own model supplies the full context itself.
	 */
	@Override
	public @Nullable Context extractArgument(ItemStack stack) {
		return new Context(stack.copy(), ItemDisplayContext.NONE, null);
	}

}
