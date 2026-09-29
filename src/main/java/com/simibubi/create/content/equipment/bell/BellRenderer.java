package com.simibubi.create.content.equipment.bell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;

public class BellRenderer<BE extends AbstractBellBlockEntity>
	extends SafeBlockEntityRenderer<BE, BellRenderer.State> {

	/** The bell's model, and the swing it is part-way through. */
	public static class State extends CreateBlockEntityRenderState {
		public PartialModel model;
		public boolean ringing;
		public float swingAngle;
		public Direction ringAxis = Direction.NORTH;
		public float yRot;
	}

	public BellRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(BE be, State state, float partialTicks, Vec3 cameraPosition) {
		BlockState blockState = be.getBlockState();
		Direction facing = blockState.getValue(BellBlock.FACING);
		BellAttachType attachment = blockState.getValue(BellBlock.ATTACHMENT);

		state.model = be.getBellModel();
		state.ringing = be.isRinging;
		if (state.ringing) {
			state.swingAngle = getSwingAngle(be.ringingTicks + partialTicks);
			state.ringAxis = be.ringDirection.getCounterClockWise();
		}

		float rY = AngleHelper.horizontalAngle(facing);
		if (attachment == BellAttachType.SINGLE_WALL || attachment == BellAttachType.DOUBLE_WALL)
			rY += 90;
		state.yRot = rY;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		SuperByteBuffer bell = CachedBuffers.partial(state.model, state.blockState);
		if (state.ringing)
			bell.rotateCentered(state.swingAngle, state.ringAxis);
		bell.rotateCentered(AngleHelper.rad(state.yRot), Direction.UP);
		bell.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), bell);
	}

	public static float getSwingAngle(float time) {
		float t = time / 1.5f;
		return 1.2f * Mth.sin(t / (float) Math.PI) / (2.5f + t / 3.0f);
	}

}
