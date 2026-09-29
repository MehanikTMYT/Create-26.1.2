package com.simibubi.create.content.decoration.slidingDoor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.data.Couple;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

public class SlidingDoorRenderer
	extends SafeBlockEntityRenderer<SlidingDoorBlockEntity, SlidingDoorRenderer.State> {

	/** How far the door has slid or folded, and which way it swings. */
	public static class State extends CreateBlockEntityRenderState {
		public boolean draw;
		public boolean folding;
		public boolean flip;
		public Direction facing = Direction.NORTH;
		public float value;
		public float value2;
		public Vec3 offset = Vec3.ZERO;
		public Couple<PartialModel> foldingPartials;
	}

	public SlidingDoorRenderer(Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SlidingDoorBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.draw = false;

		BlockState blockState = be.getBlockState();
		if (!be.shouldRenderSpecial(blockState))
			return;

		Direction facing = blockState.getValue(DoorBlock.FACING);
		Direction movementDirection = facing.getClockWise();
		if (blockState.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT)
			movementDirection = movementDirection.getOpposite();

		float value = be.animation.getValue(partialTicks);
		float value2 = Mth.clamp(value * 10, 0, 1);

		state.draw = true;
		state.facing = facing;
		state.value = value;
		state.value2 = value2;
		state.offset = Vec3.atLowerCornerOf(movementDirection.getUnitVec3i())
			.scale(value * value * 13 / 16f)
			.add(Vec3.atLowerCornerOf(facing.getUnitVec3i())
				.scale(value2 * 1 / 32f));

		state.folding = ((SlidingDoorBlock) blockState.getBlock()).isFoldingDoor();
		if (state.folding) {
			state.foldingPartials =
				AllPartialModels.FOLDING_DOORS.get(BuiltInRegistries.BLOCK.getKey(blockState.getBlock()));
			state.flip = blockState.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		BlockState blockState = state.blockState;
		int light = state.lightCoords;

		if (state.folding) {
			boolean flip = state.flip;
			float value = state.value;

			for (boolean left : Iterate.trueAndFalse) {
				// A fresh buffer per leaf: drawing one consumes its transforms.
				SuperByteBuffer partial = CachedBuffers.partial(state.foldingPartials.get(left ^ flip), blockState);
				float f = flip ? -1 : 1;

				partial.translate(0, -1 / 512f, 0)
					.translate(Vec3.atLowerCornerOf(state.facing.getUnitVec3i())
						.scale(state.value2 * 1 / 32f));
				partial.rotateCentered(Mth.DEG_TO_RAD * AngleHelper.horizontalAngle(state.facing.getClockWise()),
					Direction.UP);
				if (flip)
					partial.translate(0, 0, 1);
				partial.rotateYDegrees(91 * f * value * value);
				if (!left)
					partial.translate(0, 0, f / 2f)
						.rotateYDegrees(-181 * f * value * value);
				if (flip)
					partial.translate(0, 0, -1 / 2f);
				partial.light(light);
				SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), partial);
			}
			return;
		}

		for (DoubleBlockHalf half : DoubleBlockHalf.values())
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.block(blockState.setValue(DoorBlock.OPEN, false)
					.setValue(DoorBlock.HALF, half))
					.translate(0, half == DoubleBlockHalf.UPPER ? 1 - 1 / 512f : 0, 0)
					.translate(state.offset)
					.light(light));
	}

}
