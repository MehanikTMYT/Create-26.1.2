package com.simibubi.create.content.trains.bogey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.trains.bogey.BogeySizes.BogeySize;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BogeyBlockEntityRenderer<T extends AbstractBogeyBlockEntity>
	extends SafeBlockEntityRenderer<T, BogeyBlockEntityRenderer.State> {

	public static class State extends CreateBlockEntityRenderState {
		BogeyStyle style;
		BogeySize size;
		CompoundTag bogeyData;
		float angle;
		Direction.Axis axis;
	}

	public BogeyBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(T be, State state, float partialTicks, Vec3 cameraPosition) {
		BlockState blockState = be.getBlockState();
		if (!(blockState.getBlock() instanceof AbstractBogeyBlock<?> bogey)) {
			state.style = null;
			return;
		}

		state.style = be.getStyle();
		state.size = bogey.getSize();
		state.bogeyData = be.getBogeyData();
		state.angle = be.getVirtualAngle(partialTicks);
		state.axis = blockState.getValue(AbstractBogeyBlock.AXIS);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.style == null)
			return;

		ms.pushPose();
		ms.translate(.5f, .5f, .5f);
		if (state.axis == Direction.Axis.X)
			ms.mulPose(Axis.YP.rotationDegrees(90));
		state.style.render(state.size, state.partialTicks, ms, collector, state.lightCoords, OverlayTexture.NO_OVERLAY,
			state.angle, state.bogeyData, false);
		ms.popPose();
	}
}
