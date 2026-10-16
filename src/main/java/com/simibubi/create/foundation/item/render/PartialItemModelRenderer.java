package com.simibubi.create.foundation.item.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.model.BlockModelLayers;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.RenderTypes;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;

import org.jspecify.annotations.Nullable;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws one piece of a code-rendered item.
 *
 * <p>Create's custom item renderers are built out of partial models, each drawn in a pass the
 * renderer picks - the body opaque, a display translucent, an indicator unlit. Until 26.1 that was
 * done by walking the model's quads into a {@code VertexConsumer} obtained from a
 * {@code MultiBufferSource}, through a mutable singleton that also had to decide whether the model
 * was itself custom-rendered and bounce back into {@code IClientItemExtensions}.
 *
 * <p>Both halves of that are gone. There is no buffer source at draw time - a
 * {@link SubmitNodeCollector} takes the work and calls back with a consumer later - and there is no
 * {@code getCustomRenderer} to bounce into, because a code-rendered item is now a
 * {@link net.minecraft.client.renderer.special.SpecialModelRenderer} that the collector drives
 * directly. What survives is the one thing this class was really for: <em>this geometry, in that
 * pass</em>. {@code submitCustomGeometry} carries exactly that, so the helper is a short-lived
 * value rather than a singleton, and the geometry is a {@link SuperByteBuffer} - which is what
 * Create's partial models bake into anyway.
 */
public final class PartialItemModelRenderer {

	private final PoseStack ms;
	private final SubmitNodeCollector collector;
	private final int light;
	private final int overlay;
	private final ItemStack stack;
	private final @Nullable ItemModel original;

	private PartialItemModelRenderer(PoseStack ms, SubmitNodeCollector collector, int light, int overlay,
		ItemStack stack, @Nullable ItemModel original) {
		this.ms = ms;
		this.collector = collector;
		this.light = light;
		this.overlay = overlay;
		this.stack = stack;
		this.original = original;
	}

	public static PartialItemModelRenderer of(PoseStack ms, SubmitNodeCollector collector, int light, int overlay,
		ItemStack stack, @Nullable ItemModel original) {
		return new PartialItemModelRenderer(ms, collector, light, overlay, stack, original);
	}

	/** The translucent pass, as the old no-argument {@code render} used. */
	public void render(PartialModel partial) {
		render(partial, Sheets.translucentBlockSheet());
	}

	public void renderSolid(PartialModel partial) {
		render(partial, Sheets.cutoutBlockSheet());
	}

	/** Create's unshaded translucent pass. Not emissive - see {@link RenderTypes}. */
	public void renderGlowing(PartialModel partial) {
		render(partial, RenderTypes.itemGlowingTranslucent());
	}

	/** Create's unshaded opaque pass. */
	public void renderSolidGlowing(PartialModel partial) {
		render(partial, RenderTypes.itemGlowingSolid());
	}

	public void render(PartialModel partial, RenderType type) {
		render(partial, type, light);
	}

	public void render(PartialModel partial, BlockState referenceState, RenderType type) {
		render(partial, referenceState, type, light);
	}

	/** The translucent pass at a light level of this piece's own choosing. */
	public void render(PartialModel partial, int light) {
		render(partial, Sheets.translucentBlockSheet(), light);
	}

	public void renderSolid(PartialModel partial, int light) {
		render(partial, Sheets.cutoutBlockSheet(), light);
	}

	public void renderGlowing(PartialModel partial, int light) {
		render(partial, RenderTypes.itemGlowingTranslucent(), light);
	}

	public void renderSolidGlowing(PartialModel partial, int light) {
		render(partial, RenderTypes.itemGlowingSolid(), light);
	}

	public void render(PartialModel partial, RenderType type, int light) {
		render(CachedBuffers.partial(partial, Blocks.AIR.defaultBlockState()), type, light);
	}

	public void render(PartialModel partial, BlockState referenceState, RenderType type, int light) {
		render(CachedBuffers.partial(partial, referenceState), type, light);
	}

	public void render(SuperByteBuffer buffer, RenderType type) {
		render(buffer, type, light);
	}

	/**
	 * Submits already-built geometry.
	 *
	 * <p>The half-block shift is the old one: a partial model is block-space geometry spanning 0..1,
	 * and an item is drawn about its centre.
	 *
	 * <p>The light is an argument rather than the field because several of Create's renderers brighten
	 * one piece - a core, a bulb - against the rest of the item, which they did by passing a light
	 * value per call. That has nothing to do with the emissive passes and is not interchangeable with
	 * them: this drives the lightmap lookup, {@code renderGlowing} drives the shader.
	 */
	public void render(SuperByteBuffer buffer, RenderType type, int light) {
		ms.pushPose();
		ms.translate(-0.5D, -0.5D, -0.5D);
		SuperBufferSubmit.submit(collector, ms, type, buffer.light(light)
			.overlay(overlay));
		ms.popPose();
	}

	/**
	 * Draws a whole other item inside this one - the block a zapper will place, the item a controller
	 * is bound to.
	 *
	 * <p>There is no {@code ItemRenderer.render(stack, ..., BakedModel)} to call any more, and no
	 * baked model to hand it. An item is resolved into an {@link ItemStackRenderState} and then
	 * submitted, which is the same two steps vanilla itself takes for an item in hand; doing it here
	 * means the nested item goes through every layer it would normally get, including its own special
	 * renderer if it has one.
	 */
	public void renderItem(ItemStack stack, ItemDisplayContext displayContext) {
		if (stack.isEmpty())
			return;
		Minecraft mc = Minecraft.getInstance();
		ItemStackRenderState state = new ItemStackRenderState();
		mc.getItemModelResolver()
			.updateForTopItem(state, stack, displayContext, Minecraft.getInstance().level, null, 0);
		state.submit(ms, collector, light, overlay, 0);
	}

	/**
	 * Draws one block state, in the shape that state actually has.
	 *
	 * <p>This is not the same as drawing the block's item: a state carries properties - a slab half, a
	 * stair facing - that the inventory icon throws away, and the callers that use this want the state
	 * they captured. {@code BlockRenderDispatcher#getBlockModel} is gone along with the dispatcher, so
	 * the state's model is resolved the way Create resolves any other, and its chunk layer decides the
	 * pass rather than being assumed.
	 */
	public void renderBlock(BlockState state) {
		RenderType type = switch (BlockModelLayers.of(state)) {
			case SOLID, CUTOUT -> Sheets.cutoutBlockSheet();
			case TRANSLUCENT -> Sheets.translucentBlockSheet();
		};
		render(CachedBuffers.block(state), type);
	}

	/**
	 * Draws the item's ordinary model, here, under the transform currently on the stack.
	 *
	 * <p>Only the renderers that moved the base model somewhere need this - most let
	 * {@link CustomRenderedItemModel} submit it for them, before the custom layer. It is a separate
	 * operation from {@link #renderItem} because the item's own model is <em>this</em> wrapper:
	 * resolving the stack again would come straight back here.
	 *
	 * <p>The render state is left in its default display context, so the model is drawn with no item
	 * transform at all - which is what {@code ItemRenderer.render(stack, NONE, ...)} did for the one
	 * renderer that used to call it, and what walking a baked model's quads did for the others.
	 */
	public void renderOriginal(ItemDisplayContext resolveContext) {
		if (original == null)
			return;
		Minecraft mc = Minecraft.getInstance();
		ItemStackRenderState state = new ItemStackRenderState();
		original.update(state, stack, mc.getItemModelResolver(), resolveContext, Minecraft.getInstance().level, null, 0);
		state.submit(ms, collector, light, overlay, 0);
	}

	public PoseStack getPoseStack() {
		return ms;
	}

	public SubmitNodeCollector getCollector() {
		return collector;
	}

	public int getLight() {
		return light;
	}

	public int getOverlay() {
		return overlay;
	}

}
