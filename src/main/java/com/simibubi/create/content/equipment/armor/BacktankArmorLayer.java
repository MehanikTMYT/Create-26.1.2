package com.simibubi.create.content.equipment.armor;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.mixin.accessor.EntityRenderDispatcherAccessor;
import com.simibubi.create.foundation.mixin.accessor.LivingEntityRendererAccessor;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.ExtractingRenderLayer;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.state.BlockState;

public class BacktankArmorLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M>
	implements ExtractingRenderLayer<S> {

	// See ExtractingRenderLayer: a fresh render state is allocated per entity per frame, so keying off
	// it here and removing in submit is a one-shot per-frame handoff, not a cache.
	private final Map<S, BacktankRenderData> extracted = new WeakHashMap<>();

	public BacktankArmorLayer(RenderLayerParent<S, M> renderer) {
		super(renderer);
	}

	private record BacktankRenderData(BacktankItem item, boolean hasGlint, float renderTime) {
	}

	@Override
	public void extractForLayer(LivingEntity entity, S state, float partialTick) {
		if (state.hasPose(Pose.SLEEPING))
			return;

		BacktankItem item = BacktankItem.getWornBy(entity);
		if (item == null)
			return;

		boolean hasGlint = entity.getItemBySlot(BacktankItem.SLOT)
			.hasFoil();
		extracted.put(state, new BacktankRenderData(item, hasGlint, AnimationTime.getRenderTime(entity.level())));
	}

	@Override
	public void submit(PoseStack ms, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		BacktankRenderData data = extracted.remove(state);
		if (data == null)
			return;

		M entityModel = getParentModel();
		if (!(entityModel instanceof HumanoidModel<?> model))
			return;

		BlockState renderedState = data.item()
			.getBlock()
			.defaultBlockState()
			.setValue(BacktankBlock.HORIZONTAL_FACING, Direction.SOUTH);
		SuperByteBuffer backtank = CachedBuffers.deferredBlock(renderedState);
		SuperByteBuffer cogs = CachedBuffers.deferredPartial(BacktankRenderer.getCogsModel(renderedState), renderedState);
		SuperByteBuffer nob = CachedBuffers.deferredPartial(BacktankRenderer.getShaftModel(renderedState), renderedState);

		ms.pushPose();

		model.body.translateAndRotate(ms);
		ms.translate(-1 / 2f, 10 / 16f, 1f);
		ms.scale(1, -1, -1);

		RenderType renderType = Sheets.cutoutBlockSheet();

		backtank.disableDiffuse()
			.light(light);
		submitWithFoil(collector, ms, renderType, backtank, data.hasGlint());

		nob.disableDiffuse()
			.translate(0, -3f / 16, 0)
			.light(light);
		submitWithFoil(collector, ms, renderType, nob, data.hasGlint());

		cogs.center()
			.rotateYDegrees(180)
			.uncenter()
			.translate(0, 6.5f / 16, 11f / 16)
			.rotate(AngleHelper.rad(2 * data.renderTime() % 360), Direction.EAST)
			.translate(0, -6.5f / 16, -11f / 16);

		cogs.disableDiffuse()
			.light(light);
		submitWithFoil(collector, ms, renderType, cogs, data.hasGlint());

		ms.popPose();
	}

	// The old immediate-mode path composited the glint overlay into one VertexConsumer
	// (ItemRenderer.getFoilBuffer). submitCustomGeometry only ever hands back one consumer per call, so
	// the overlay is submitted as a second draw of the same buffer under the glint render type instead.
	private static void submitWithFoil(SubmitNodeCollector collector, PoseStack ms, RenderType renderType,
		SuperByteBuffer buffer, boolean hasGlint) {
		SuperBufferSubmit.submit(collector, ms, renderType, buffer);
		if (hasGlint)
			SuperBufferSubmit.submit(collector, ms, ItemFeatureRenderer.getFoilRenderType(renderType, false), buffer);
	}

	public static void registerOnAll(EntityRenderDispatcher renderManager) {
		var accessor = (EntityRenderDispatcherAccessor) renderManager;
		for (EntityRenderer<?, ?> renderer : accessor.create$getPlayerRenderers().values())
			registerOn(renderer);
		for (EntityRenderer<?, ?> renderer : accessor.create$getRenderers().values())
			registerOn(renderer);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static void registerOn(EntityRenderer<?, ?> entityRenderer) {
		if (!(entityRenderer instanceof LivingEntityRenderer<?, ?, ?> livingRenderer))
			return;
		if (!(livingRenderer.getModel() instanceof HumanoidModel))
			return;
		BacktankArmorLayer<?, ?> layer = new BacktankArmorLayer((RenderLayerParent) livingRenderer);
		((LivingEntityRendererAccessor) livingRenderer).create$callAddLayer((RenderLayer) layer);
	}

}
