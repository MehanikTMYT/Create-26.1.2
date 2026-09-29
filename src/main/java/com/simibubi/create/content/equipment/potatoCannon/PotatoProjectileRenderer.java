package com.simibubi.create.content.equipment.potatoCannon;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * PORT(26.1): entity renderers extract a render state and submit it later. The render mode's transform reads the
 * entity (motion, stuck state), so it is evaluated during extraction and carried as a matrix; the item goes through
 * the item model resolver like vanilla's thrown items.
 */
public class PotatoProjectileRenderer extends EntityRenderer<PotatoProjectileEntity, PotatoProjectileRenderer.State> {

	private final ItemModelResolver itemModelResolver;

	public PotatoProjectileRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PotatoProjectileEntity entity, State state, float pt) {
		super.extractRenderState(entity, state, pt);
		ItemStack item = entity.getItem();
		state.empty = item.isEmpty();
		if (state.empty)
			return;
		itemModelResolver.updateForNonLiving(state.item, item, ItemDisplayContext.GROUND, entity);

		PoseStack ms = new PoseStack();
		ms.translate(0, entity.getBoundingBox()
			.getYsize() / 2 - 1 / 8f, 0);
		entity.getRenderMode()
			.transform(ms, entity, pt);
		state.transform.set(ms.last()
			.pose());
	}

	@Override
	public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.empty) {
			ms.pushPose();
			ms.mulPose(state.transform);
			state.item.submit(ms, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			ms.popPose();
		}
		super.submit(state, ms, collector, camera);
	}

	public static class State extends EntityRenderState {
		public final ItemStackRenderState item = new ItemStackRenderState();
		public final Matrix4f transform = new Matrix4f();
		public boolean empty = true;
	}
}
