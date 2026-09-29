package com.simibubi.create.content.logistics.tunnel;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.FlapStuffs;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public class BeltTunnelRenderer extends SmartBlockEntityRenderer<BeltTunnelBlockEntity, BeltTunnelRenderer.State> {

	/** One flap per open side, each at its own point in its swing. */
	public static class State extends SmartBlockEntityRenderState {
		public boolean drawFlaps;
		public final Map<Direction, Float> flaps = new EnumMap<>(Direction.class);
	}

	public BeltTunnelRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(BeltTunnelBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.flaps.clear();
		state.drawFlaps = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.drawFlaps)
			return;

		for (Direction direction : Iterate.directions) {
			if (!be.flaps.containsKey(direction))
				continue;
			state.flaps.put(direction, be.flaps.get(direction)
				.getValue(partialTicks));
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.drawFlaps)
			return;

		for (Map.Entry<Direction, Float> entry : state.flaps.entrySet())
			FlapStuffs.submitFlaps(ms, collector, RenderTypes.solidMovingBlock(),
				() -> CachedBuffers.partial(AllPartialModels.BELT_TUNNEL_FLAP, state.blockState),
				FlapStuffs.TUNNEL_PIVOT, entry.getKey(), entry.getValue(), 0, state.lightCoords);
	}

}
