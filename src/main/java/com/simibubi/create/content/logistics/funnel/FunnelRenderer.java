package com.simibubi.create.content.logistics.funnel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.FlapStuffs;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FunnelRenderer extends SmartBlockEntityRenderer<FunnelBlockEntity, FunnelRenderer.State> {

	/** How far open the funnel's flap has swung, and which way the funnel faces. */
	public static class State extends SmartBlockEntityRenderState {
		public boolean drawFlap;
		public PartialModel flapModel;
		public Direction funnelFacing;
		public float flapness;
		public float flapOffset;
	}

	public FunnelRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FunnelBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.drawFlap = false;
		if (!be.hasFlap() || VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		BlockState blockState = be.getBlockState();
		state.flapModel = blockState.getBlock() instanceof FunnelBlock ? AllPartialModels.FUNNEL_FLAP
			: AllPartialModels.BELT_FUNNEL_FLAP;
		state.funnelFacing = FunnelBlock.getFunnelFacing(blockState);
		state.flapness = be.flap.getValue(partialTicks);
		state.flapOffset = -be.getFlapOffset();
		state.drawFlap = state.funnelFacing != null;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.drawFlap)
			return;

		FlapStuffs.submitFlaps(ms, collector, RenderTypes.solidMovingBlock(),
			() -> CachedBuffers.partial(state.flapModel, state.blockState), FlapStuffs.FUNNEL_PIVOT,
			state.funnelFacing, state.flapness, state.flapOffset, state.lightCoords);
	}

}
