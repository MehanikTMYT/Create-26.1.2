package com.simibubi.create.content.kinetics.clock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.clock.CuckooClockBlockEntity.Animation;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CuckooClockRenderer
	extends KineticBlockEntityRenderer<CuckooClockBlockEntity, CuckooClockRenderer.State> {

	/** Hand angles, how far the doors have swung, and which figure is coming out. */
	public static class State extends KineticBlockEntityRenderState {
		public Direction facing = Direction.NORTH;
		public float hourAngle;
		public float minuteAngle;
		public float doorAngle;
		public PartialModel figure;
		public float figureOffset;
	}

	public CuckooClockRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(CuckooClockBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.figure = null;
		state.facing = be.getBlockState()
			.getValue(CuckooClockBlock.HORIZONTAL_FACING);
		state.hourAngle = be.hourHand.getValue(partialTicks);
		state.minuteAngle = be.minuteHand.getValue(partialTicks);

		float angle = 0;
		if (be.animationType != null) {
			float value = be.animationProgress.getValue(partialTicks);
			int step = be.animationType == Animation.SURPRISE ? 3 : 15;
			for (int phase = 30; phase <= 60; phase += step) {
				float local = value - phase;
				if (local < -step / 3)
					continue;
				else if (local < 0)
					angle = Mth.lerp(((value - (phase - 5)) / 5), 0, 135);
				else if (local < step / 3)
					angle = 135;
				else if (local < 2 * step / 3)
					angle = Mth.lerp(((value - (phase + 5)) / 5), 135, 0);
			}
		}
		state.doorAngle = angle;

		if (be.animationType != Animation.NONE) {
			state.figure = be.animationType == Animation.PIG ? AllPartialModels.CUCKOO_PIG
				: AllPartialModels.CUCKOO_CREEPER;
			state.figureOffset = -(angle / 135) * 1 / 2f + 10 / 16f;
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		BlockState blockState = state.blockState;
		Direction direction = state.facing;
		int light = state.lightCoords;

		// Hands
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			rotateHand(CachedBuffers.partial(AllPartialModels.CUCKOO_HOUR_HAND, blockState), state.hourAngle,
				direction).light(light));
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			rotateHand(CachedBuffers.partial(AllPartialModels.CUCKOO_MINUTE_HAND, blockState), state.minuteAngle,
				direction).light(light));

		// Doors
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			rotateDoor(CachedBuffers.partial(AllPartialModels.CUCKOO_LEFT_DOOR, blockState), state.doorAngle, true,
				direction).light(light));
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			rotateDoor(CachedBuffers.partial(AllPartialModels.CUCKOO_RIGHT_DOOR, blockState), state.doorAngle, false,
				direction).light(light));

		// Figure
		if (state.figure == null)
			return;

		SuperByteBuffer figure = CachedBuffers.partial(state.figure, blockState);
		figure.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(direction.getCounterClockWise())),
			Direction.UP);
		figure.translate(state.figureOffset, 0, 0);
		figure.light(light);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), figure);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(State state) {
		BlockState blockState = state.renderedBlockState;
		return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, blockState, blockState
			.getValue(CuckooClockBlock.HORIZONTAL_FACING)
			.getOpposite());
	}

	private SuperByteBuffer rotateHand(SuperByteBuffer buffer, float angle, Direction facing) {
		float pivotX = 2 / 16f;
		float pivotY = 6 / 16f;
		float pivotZ = 8 / 16f;
		buffer.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing.getCounterClockWise())), Direction.UP);
		buffer.translate(pivotX, pivotY, pivotZ);
		buffer.rotate(AngleHelper.rad(angle), Direction.EAST);
		buffer.translate(-pivotX, -pivotY, -pivotZ);
		return buffer;
	}

	private SuperByteBuffer rotateDoor(SuperByteBuffer buffer, float angle, boolean left, Direction facing) {
		float pivotX = 2 / 16f;
		float pivotY = 0;
		float pivotZ = (left ? 6 : 10) / 16f;
		buffer.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing.getCounterClockWise())), Direction.UP);
		buffer.translate(pivotX, pivotY, pivotZ);
		buffer.rotate(AngleHelper.rad(angle) * (left ? -1 : 1), Direction.UP);
		buffer.translate(-pivotX, -pivotY, -pivotZ);
		return buffer;
	}

}
