package com.simibubi.create.content.equipment.toolbox;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public class ToolboxRenderer extends SmartBlockEntityRenderer<ToolboxBlockEntity, ToolboxRenderer.State> {

	/** How far the lid has swung open and how far the drawers have slid out. */
	public static class State extends SmartBlockEntityRenderState {
		public PartialModel lidModel;
		public float facingYRot;
		public float lidAngle;
		public float drawerOffset;
	}

	public ToolboxRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(ToolboxBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		Direction facing = be.getBlockState()
			.getValue(ToolboxBlock.FACING)
			.getOpposite();
		state.facingYRot = -facing.toYRot();
		state.lidModel = AllPartialModels.TOOLBOX_LIDS.get(be.getColor());
		state.lidAngle = be.lid.getValue(partialTicks);
		state.drawerOffset = be.drawers.getValue(partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
			CachedBuffers.partial(state.lidModel, state.blockState)
				.center()
				.rotateYDegrees(state.facingYRot)
				.uncenter()
				.translate(0, 6 / 16f, 12 / 16f)
				.rotateXDegrees(135 * state.lidAngle)
				.translate(0, -6 / 16f, -12 / 16f)
				.light(state.lightCoords));

		for (int offset : Iterate.zeroAndOne)
			// A fresh drawer buffer per pass: drawing one consumes its transforms.
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.partial(AllPartialModels.TOOLBOX_DRAWER, state.blockState)
					.center()
					.rotateYDegrees(state.facingYRot)
					.uncenter()
					.translate(0, offset * 1 / 8f, -state.drawerOffset * .175f * (2 - offset))
					.light(state.lightCoords));
	}

}
