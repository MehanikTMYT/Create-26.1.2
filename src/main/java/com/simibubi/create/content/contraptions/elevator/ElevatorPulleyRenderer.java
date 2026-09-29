package com.simibubi.create.content.contraptions.elevator;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.contraptions.pulley.AbstractPulleyRenderer;
import com.simibubi.create.content.contraptions.pulley.PulleyRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ElevatorPulleyRenderer
	extends KineticBlockEntityRenderer<ElevatorPulleyBlockEntity, ElevatorPulleyRenderer.State> {

	/** Which kind of belt piece hangs at a given height, and the light there. */
	public enum Piece {
		MAGNET, HALF_BELT, BELT
	}

	public record Segment(Piece piece, float offset, int light) {
	}

	public static class State extends KineticBlockEntityRenderState {
		public boolean draw;
		public float offset;
		public float blockStateAngle;
		public float beltScrollOffset;
		public Direction coilFacing = Direction.NORTH;
		public final List<Segment> segments = new ArrayList<>();
	}

	public ElevatorPulleyRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * The belt runs the whole height of the shaft, far past the pulley's own block.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(ElevatorPulleyBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.segments.clear();
		state.draw = true;

		float offset = PulleyRenderer.getBlockEntityOffset(partialTicks, be);
		boolean running = PulleyRenderer.isPulleyRunning(be);
		BlockState blockState = be.getBlockState();

		state.offset = offset;
		state.coilFacing = blockState.getValue(ElevatorPulleyBlock.HORIZONTAL_FACING);
		state.blockStateAngle = 180 + AngleHelper.horizontalAngle(state.coilFacing);
		state.beltScrollOffset = (float) ((-(offset + .5) - Math.floor(-(offset + .5))) / 2);

		LevelAccessor world = be.getLevel();
		BlockPos pos = be.getBlockPos();

		if (running || offset == 0)
			addSegment(state, world, pos, Piece.MAGNET, offset);

		if (offset == 0)
			return;

		float f = offset % 1;
		if (f < .25f || f > .75f)
			addSegment(state, world, pos, Piece.HALF_BELT, f > .75f ? f - 1 : f);

		if (!running)
			return;

		for (int i = 0; i < offset - .25f; i++)
			addSegment(state, world, pos, Piece.BELT, offset - i);
	}

	private static void addSegment(State state, LevelAccessor world, BlockPos pos, Piece piece, float offset) {
		BlockPos actualPos = pos.below((int) offset);
		int light = LevelRenderer.getLightCoords(LevelRenderer.BrightnessGetter.DEFAULT, world,
			world.getBlockState(actualPos), actualPos);
		state.segments.add(new Segment(piece, offset, light));
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (!state.draw)
			return;

		SpriteShiftEntry beltShift = AllSpriteShifts.ELEVATOR_BELT;
		SpriteShiftEntry coilShift = AllSpriteShifts.ELEVATOR_COIL;

		// The magnet is drawn before the coil, as the old code did.
		for (Segment segment : state.segments)
			if (segment.piece() == Piece.MAGNET)
				SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
					rotated(AllPartialModels.ELEVATOR_MAGNET, state).translate(0, -segment.offset(), 0)
						.light(segment.light()));

		SuperByteBuffer rotatedCoil = getRotatedCoil(state);
		if (state.offset == 0) {
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
				rotatedCoil.light(state.lightCoords));
			return;
		}

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			AbstractPulleyRenderer.scrollCoil(rotatedCoil, coilShift, state.offset, 2)
				.light(state.lightCoords));

		float spriteSize = beltShift.getTarget()
			.getV1()
			- beltShift.getTarget()
				.getV0();

		for (Segment segment : state.segments) {
			if (segment.piece() == Piece.MAGNET)
				continue;
			// A fresh belt buffer per length: drawing one consumes its transforms.
			SuperByteBuffer belt = rotated(segment.piece() == Piece.HALF_BELT ? AllPartialModels.ELEVATOR_BELT_HALF
				: AllPartialModels.ELEVATOR_BELT, state);
			belt.shiftUVScrolling(beltShift, state.beltScrollOffset * spriteSize)
				.translate(0, -segment.offset(), 0)
				.light(segment.light());
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), belt);
		}
	}

	private static SuperByteBuffer rotated(
		dev.engine_room.flywheel.lib.model.baked.PartialModel model, State state) {
		return CachedBuffers.partial(model, state.blockState)
			.center()
			.rotateYDegrees(state.blockStateAngle)
			.uncenter();
	}

	@Override
	protected BlockState getRenderedBlockState(ElevatorPulleyBlockEntity be) {
		return shaft(getRotationAxisOf(be));
	}

	protected SuperByteBuffer getRotatedCoil(State state) {
		return CachedBuffers.partialFacing(AllPartialModels.ELEVATOR_COIL, state.blockState, state.coilFacing);
	}

}
