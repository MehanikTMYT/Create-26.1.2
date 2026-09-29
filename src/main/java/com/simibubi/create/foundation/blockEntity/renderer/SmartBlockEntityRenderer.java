package com.simibubi.create.foundation.blockEntity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.redstone.link.LinkRenderer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderState;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/**
 * Base for the renderers of block entities that carry behaviours.
 *
 * Its whole job used to be two calls at the top of every subclass's render: draw the filter slots, draw
 * the link frequency slots. Both now happen a phase earlier, so the split runs through this class too -
 * {@link #extractSafe} gathers the slots, {@link #submitSafe} places them, and a subclass that overrides
 * either one calls {@code super} to keep its behaviours drawn.
 */
public abstract class SmartBlockEntityRenderer<T extends SmartBlockEntity, S extends SmartBlockEntityRenderState>
	extends SafeBlockEntityRenderer<T, S> {

	protected final ItemModelResolver itemModelResolver;
	protected final Font font;

	public SmartBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
		font = context.font();
	}

	/**
	 * Behaviour slots and nothing else, for blocks whose renderer exists only to draw its filters.
	 *
	 * The generic base cannot build its own state, so each concrete renderer names the state class it
	 * wants. That makes a missing declaration a compile error instead of a cast failure mid-frame.
	 */
	public static class Plain extends SmartBlockEntityRenderer<SmartBlockEntity, SmartBlockEntityRenderState> {

		public Plain(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public SmartBlockEntityRenderState createRenderState() {
			return new SmartBlockEntityRenderState();
		}
	}

	@Override
	protected void extractSafe(T blockEntity, S state, float partialTicks, Vec3 cameraPosition) {
		state.valueBoxes.clear();
		state.nameplate = null;
		FilteringRenderer.extractOnBlockEntity(blockEntity, state.valueBoxes, itemModelResolver);
		LinkRenderer.extractOnBlockEntity(blockEntity, state.valueBoxes, itemModelResolver);
	}

	@Override
	protected void submitSafe(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		for (ValueBoxRenderState box : state.valueBoxes.active())
			ValueBoxRenderer.submitValueBox(box, ms, collector, state.lightCoords);
		submitNameplate(state, ms, collector, camera);
	}

	/**
	 * Decides whether this block should show a name right now, and under what text.
	 *
	 * Every condition here is a live read - where the player is looking, how far away they are - so it
	 * cannot wait until submission. Subclasses call this from their own extraction when they have a name
	 * worth showing.
	 */
	protected void extractNameplateOnHover(T blockEntity, S state, Component tag, float yOffset) {
		Minecraft mc = Minecraft.getInstance();
		if (blockEntity.isVirtual())
			return;
		if (mc.player == null)
			return;
		if (mc.player.distanceToSqr(Vec3.atCenterOf(blockEntity.getBlockPos())) > 4096.0f)
			return;
		HitResult hitResult = mc.hitResult;
		if (!(hitResult instanceof BlockHitResult bhr) || bhr.getType() == Type.MISS || !bhr.getBlockPos()
			.equals(blockEntity.getBlockPos()))
			return;

		state.nameplate = tag;
		state.nameplateYOffset = yOffset;
		state.nameplateBackgroundColor =
			(int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
	}

	private void submitNameplate(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		Component tag = state.nameplate;
		if (tag == null)
			return;

		ms.pushPose();
		ms.translate(0.5, state.nameplateYOffset + 0.25f, 0.5);
		ms.mulPose(camera.orientation);
		ms.scale(0.025F, -0.025F, 0.025F);

		float x = -font.width(tag) / 2f;
		collector.submitText(ms, x, 0, tag.getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH,
			state.lightCoords, 553648127, state.nameplateBackgroundColor, 0);
		collector.submitText(ms, x, 0, tag.getVisualOrderText(), false, Font.DisplayMode.NORMAL,
			state.lightCoords, -1, 0, 0);
		ms.popPose();
	}

}
