package com.simibubi.create.content.logistics.chute;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.logistics.chute.ChuteRenderer.ChuteItem;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

public class SmartChuteRenderer
	extends SmartBlockEntityRenderer<SmartChuteBlockEntity, SmartChuteRenderer.State> {

	/** Filter slots from the smart base, plus the item the chute is carrying. */
	public static class State extends SmartBlockEntityRenderState {
		public final ChuteItem chuteItem = new ChuteItem();
	}

	public SmartChuteRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SmartChuteBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.chuteItem.item.clear();
		if (be.item.isEmpty())
			return;
		if (be.itemPosition.getValue(partialTicks) > 0)
			return;

		ChuteRenderer.extractItem(be, state.chuteItem, partialTicks, itemModelResolver);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);
		ChuteRenderer.submitItem(state.chuteItem, ms, collector, state.lightCoords);
	}

}
