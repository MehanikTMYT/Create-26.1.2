package com.simibubi.create.content.decoration.steamWhistle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock.WhistleSize;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class WhistleRenderer extends SafeBlockEntityRenderer<WhistleBlockEntity, WhistleRenderer.State> {

	/** The mouth of the whistle and how far it has lifted, wiggle included. */
	public static class State extends CreateBlockEntityRenderState {
		public boolean draw;
		public PartialModel mouth;
		public float yRot;
		public float offset;
	}

	public WhistleRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(WhistleBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.draw = false;

		BlockState blockState = be.getBlockState();
		if (!(blockState.getBlock() instanceof WhistleBlock))
			return;

		Direction direction = blockState.getValue(WhistleBlock.FACING);
		WhistleSize size = blockState.getValue(WhistleBlock.SIZE);

		float offset = be.animation.getValue(partialTicks);
		if (be.animation.getChaseTarget() > 0 && be.animation.getValue() > 0.5f) {
			float wiggleProgress = (AnimationTime.getTicks(be.getLevel()) + partialTicks) / 8f;
			offset -= Math.sin(wiggleProgress * (2 * Mth.PI) * (4 - size.ordinal())) / 16f;
		}

		state.draw = true;
		state.mouth = size == WhistleSize.LARGE ? AllPartialModels.WHISTLE_MOUTH_LARGE
			: size == WhistleSize.MEDIUM ? AllPartialModels.WHISTLE_MOUTH_MEDIUM
				: AllPartialModels.WHISTLE_MOUTH_SMALL;
		state.yRot = AngleHelper.horizontalAngle(direction);
		state.offset = offset;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			CachedBuffers.partial(state.mouth, state.blockState)
				.center()
				.rotateYDegrees(state.yRot)
				.uncenter()
				.translate(0, state.offset * 4 / 16f, 0)
				.light(state.lightCoords));
	}

}
