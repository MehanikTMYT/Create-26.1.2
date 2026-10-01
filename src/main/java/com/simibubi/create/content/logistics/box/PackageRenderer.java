package com.simibubi.create.content.logistics.box;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class PackageRenderer extends EntityRenderer<PackageEntity, PackageRenderer.State> {

	public PackageRenderer(Context pContext) {
		super(pContext);
		shadowRadius = 0.5f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	// PORT(26.1): render states. The model choice and yaw are captured at extraction; drawing is submitted as
	// custom geometry. Packages are drawn here only when Flywheel is not visualizing them, as before.
	@Override
	public void extractRenderState(PackageEntity entity, State state, float pt) {
		super.extractRenderState(entity, state, pt);
		state.model = null;
		if (VisualizationManager.supportsVisualization(entity.level()))
			return;
		ItemStack box = entity.box;
		if (box.isEmpty() || !PackageItem.isPackage(box))
			box = AllBlocks.CARDBOARD_BLOCK.asStack();
		state.model = AllPartialModels.PACKAGES.get(BuiltInRegistries.ITEM.getKey(box.getItem()));
		state.yaw = entity.getYRot(pt);
		state.entityId = entity.getId();
	}

	@Override
	public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.model != null)
			submitBox(state.model, state.yaw, state.lightCoords, state.entityId, ms, collector);
		super.submit(state, ms, collector, camera);
	}

	private static SuperByteBuffer boxBuffer(PartialModel model, float yaw, int light, int entityId) {
		// A fresh buffer per draw: submission is deferred, so a shared cached buffer would take the last
		// package's transform for every package drawn in the frame.
		SuperByteBuffer sbb = CachedBuffers.deferredPartial(model, Blocks.AIR.defaultBlockState());
		sbb.translate(-.5, 0, -.5)
			.rotateCentered(-AngleHelper.rad(yaw + 90), Direction.UP)
			.light(light)
			.nudge(entityId);
		return sbb;
	}

	public static void submitBox(PartialModel model, float yaw, int light, int entityId, PoseStack ms,
		SubmitNodeCollector collector) {
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), boxBuffer(model, yaw, light, entityId));
	}

	public static class State extends EntityRenderState {
		public PartialModel model;
		public float yaw;
		public int entityId;
	}

}
