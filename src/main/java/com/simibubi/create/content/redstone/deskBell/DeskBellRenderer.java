package com.simibubi.create.content.redstone.deskBell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class DeskBellRenderer extends SmartBlockEntityRenderer<DeskBellBlockEntity, DeskBellRenderer.State> {

	/** How far the plunger is pressed and how hard the bell is still ringing. */
	public static class State extends SmartBlockEntityRenderState {
		public boolean draw;
		public Direction facing = Direction.NORTH;
		public float plunger;
		public float wobbleX;
		public float wobbleZ;
	}

	public DeskBellRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(DeskBellBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.draw = false;
		BlockState blockState = be.getBlockState();
		float p = be.animation.getValue(partialTicks);
		if (p < 0.004 && !blockState.getOptionalValue(DeskBellBlock.POWERED)
			.orElse(false))
			return;

		float f = (float) (1 - 4 * Math.pow((Math.max(p - 0.5, 0)) - 0.5, 2));
		float f2 = (float) (Math.pow(p, 1.25f));

		state.draw = true;
		state.facing = blockState.getValue(DeskBellBlock.FACING);
		state.plunger = f;
		state.wobbleX = f2 * 8 * Mth.sin(p * Mth.PI * 4 + be.animationOffset);
		state.wobbleZ = f2 * 8 * Mth.cos(p * Mth.PI * 4 + be.animationOffset);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.draw)
			return;

		Direction facing = state.facing;

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			CachedBuffers.partial(AllPartialModels.DESK_BELL_PLUNGER, state.blockState)
				.center()
				.rotateYDegrees(AngleHelper.horizontalAngle(facing))
				.rotateXDegrees(AngleHelper.verticalAngle(facing) + 90)
				.uncenter()
				.translate(0, state.plunger * -.75f / 16f, 0)
				.light(state.lightCoords));

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			CachedBuffers.partial(AllPartialModels.DESK_BELL_BELL, state.blockState)
				.center()
				.rotateYDegrees(AngleHelper.horizontalAngle(facing))
				.rotateXDegrees(AngleHelper.verticalAngle(facing) + 90)
				.translate(0, -1 / 16, 0)
				.rotateXDegrees(state.wobbleX)
				.rotateZDegrees(state.wobbleZ)
				.translate(0, 1 / 16, 0)
				.scale(0.995f)
				.uncenter()
				.light(state.lightCoords));
	}

}
