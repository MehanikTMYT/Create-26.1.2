package com.simibubi.create.content.equipment.hats;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.schedule.hat.TrainHatInfo;
import com.simibubi.create.content.trains.schedule.hat.TrainHatInfoReloadListener;
import com.simibubi.create.foundation.mixin.accessor.EntityRenderDispatcherAccessor;
import com.simibubi.create.foundation.mixin.accessor.LivingEntityRendererAccessor;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.ExtractingRenderLayer;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class CreateHatArmorLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M>
	implements ExtractingRenderLayer<S> {

	// EntityRenderer#createRenderState allocates a fresh state per entity per frame; keying off the
	// instance here and removing it in submit makes this a one-shot per-frame handoff, not a cache.
	private final Map<S, HatRenderData> extracted = new WeakHashMap<>();

	public CreateHatArmorLayer(RenderLayerParent<S, M> renderer) {
		super(renderer);
	}

	private record HatRenderData(PartialModel hat, TrainHatInfo info) {
	}

	@Override
	public void extractForLayer(LivingEntity entity, S state, float partialTick) {
		PartialModel hat = EntityHats.getHatFor(entity);
		if (hat == null)
			return;
		extracted.put(state, new HatRenderData(hat, TrainHatInfoReloadListener.getHatInfoFor(entity)));
	}

	@Override
	public void submit(PoseStack ms, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		HatRenderData data = extracted.remove(state);
		if (data == null)
			return;

		ms.pushPose();

		var msr = TransformStack.of(ms);
		TrainHatInfo info = data.info();
		// PORT(26.1): AgeableListModel/HierarchicalModel (and their per-mob baby head-scale constants)
		// are gone; every Model<S> now exposes root() directly, and baby variants are whole separate
		// baked models (see AgeableMobRenderer) rather than one model scaled at render time. The old
		// baby-specific head offset/scale correction has no generic replacement and is dropped here.
		List<ModelPart> partsToHead = TrainHatInfo.getAdjustedPart(info, getParentModel().root(), "head");

		if (!partsToHead.isEmpty()) {
			partsToHead.forEach(part -> part.translateAndRotate(ms));

			ModelPart lastChild = partsToHead.get(partsToHead.size() - 1);
			if (!lastChild.isEmpty()) {
				Cube cube = lastChild.cubes.get(Mth.clamp(info.cubeIndex(), 0, lastChild.cubes.size() - 1));
				ms.translate(info.offset().x() / 16.0F, (cube.minY - cube.maxY + info.offset().y()) / 16.0F, info.offset().z() / 16.0F);
				float max = Math.max(cube.maxX - cube.minX, cube.maxZ - cube.minZ) / 8.0F * info.scale();
				ms.scale(max, max, max);
			}

			ms.scale(1, -1, -1);
			ms.translate(0, -2.25F / 16.0F, 0);
			msr.rotateXDegrees(-8.5F);
			BlockState air = Blocks.AIR.defaultBlockState();
			SuperBufferSubmit.submit(collector, ms, Sheets.cutoutBlockSheet(),
				CachedBuffers.deferredPartial(data.hat(), air)
					.disableDiffuse()
					.light(light));
		}

		ms.popPose();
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

		CreateHatArmorLayer<?, ?> layer = new CreateHatArmorLayer((RenderLayerParent) livingRenderer);
		((LivingEntityRendererAccessor) livingRenderer).create$callAddLayer((RenderLayer) layer);
	}
}
