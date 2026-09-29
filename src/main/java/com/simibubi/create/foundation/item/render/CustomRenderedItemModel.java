package com.simibubi.create.foundation.item.render;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * An item whose model is followed by code-drawn pieces.
 *
 * <p>Before 26.1 this was a {@code BakedModelWrapper} that did two things: answer
 * {@code isCustomRenderer() == true}, which told the item renderer to skip the baked model and call
 * the mod's {@code BlockEntityWithoutLevelRenderer} instead, and hold on to the wrapped model so
 * that renderer could draw the base item by hand. It was a dispatch marker.
 *
 * <p>Neither job exists now. There is no flag to raise - a code-drawn item is a layer carrying a
 * {@link net.minecraft.client.renderer.special.SpecialModelRenderer} - and the base model does not
 * need rescuing, because delegating to the wrapped {@link ItemModel} puts it through the ordinary
 * path first. So the wrapper is no longer a model pretending to be another model; it is a model that
 * appends one layer.
 *
 * <p>Layer order is draw order, so the item's own geometry lands before the custom pieces, which is
 * where the old renderers drew it. A renderer that wants it somewhere else - or not at all - says so
 * through {@link CustomRenderedItemModelRenderer#rendersOriginalModel}, and is handed the wrapped
 * model to draw itself.
 */
public class CustomRenderedItemModel implements ItemModel {

	private final ItemModel original;
	private final CustomRenderedItemModelRenderer renderer;

	public CustomRenderedItemModel(ItemModel original, CustomRenderedItemModelRenderer renderer) {
		this.original = original;
		this.renderer = renderer;
	}

	@Override
	public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver,
		ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
		if (renderer.rendersOriginalModel(displayContext))
			original.update(output, item, resolver, displayContext, level, owner, seed);

		output.appendModelIdentityElement(this);
		ItemStackRenderState.LayerRenderState layer = output.newLayer();
		if (item.hasFoil()) {
			layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
			output.setAnimated();
		}

		// Built here rather than in extractArgument because only update() sees the display context,
		// and several of Create's renderers draw differently in the GUI than in hand.
		layer.setupSpecialModel(renderer,
			new CustomRenderedItemModelRenderer.Context(item.copy(), displayContext, original));
	}

	public ItemModel getOriginalModel() {
		return original;
	}

}
