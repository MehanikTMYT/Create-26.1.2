package com.simibubi.create.content.contraptions.pulley;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.infrastructure.config.AllConfigs;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A pulley: a coil at the top, a magnet at the bottom, and rope in between.
 *
 * How much rope hangs, and how brightly each length of it is lit, depends on the world below the pulley,
 * so the whole chain is worked out during extraction and travels as a list of pieces. Submission then
 * cuts a fresh buffer for each one - a {@link SuperByteBuffer} is spent by the draw that consumes it, so
 * the single rope buffer the old loop reused would leave every length but the first empty.
 */
public abstract class AbstractPulleyRenderer<T extends KineticBlockEntity, S extends AbstractPulleyRenderer.State>
	extends KineticBlockEntityRenderer<T, S> {

	/** Which of the four models a hanging piece uses. */
	public enum Piece {
		MAGNET, HALF_MAGNET, ROPE, HALF_ROPE
	}

	/** One piece of the hanging chain, with the light at the height it hangs. */
	public record Segment(Piece piece, float offset, int light) {
	}

	public static class State extends KineticBlockEntityRenderState {
		public boolean draw;
		public float offset;
		public boolean running;
		public Direction coilFacing = Direction.UP;
		public final List<Segment> segments = new ArrayList<>();
	}

	private PartialModel halfRope;
	private PartialModel halfMagnet;

	public AbstractPulleyRenderer(BlockEntityRendererProvider.Context context, PartialModel halfRope,
		PartialModel halfMagnet) {
		super(context);
		this.halfRope = halfRope;
		this.halfMagnet = halfMagnet;
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * A pulley's rope reaches as far down as the configured maximum, well past its own block.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(T be, S state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.segments.clear();
		state.draw = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.draw)
			return;

		state.offset = getOffset(be, partialTicks);
		state.running = isRunning(be);
		state.coilFacing = Direction.get(AxisDirection.POSITIVE, getShaftAxis(be));

		LevelAccessor world = be.getLevel();
		BlockPos pos = be.getBlockPos();
		float offset = state.offset;

		if (state.running || offset == 0)
			addSegment(state, world, pos, offset > .25f ? Piece.MAGNET : Piece.HALF_MAGNET, offset);

		float f = offset % 1;
		if (offset > .75f && (f < .25f || f > .75f))
			addSegment(state, world, pos, Piece.HALF_ROPE, f > .75f ? f - 1 : f);

		if (!state.running)
			return;

		for (int i = 0; i < offset - 1.25f; i++)
			addSegment(state, world, pos, Piece.ROPE, offset - i - 1);
	}

	/** Records one piece, sampling the light at the block it hangs in front of. */
	protected static void addSegment(State state, LevelAccessor world, BlockPos pulleyPos, Piece piece, float offset) {
		BlockPos actualPos = pulleyPos.below((int) offset);
		int light = LevelRenderer.getLightCoords(LevelRenderer.BrightnessGetter.DEFAULT, world,
			world.getBlockState(actualPos), actualPos);
		state.segments.add(new Segment(piece, offset, light));
	}

	@Override
	protected void submitSafe(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		super.submitSafe(state, ms, collector, camera);

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			scrollCoil(getRotatedCoil(state), getCoilShift(), state.offset, 1)
				.light(state.lightCoords));

		for (Segment segment : state.segments) {
			SuperByteBuffer buffer = switch (segment.piece()) {
				case MAGNET -> buildMagnet(state);
				case HALF_MAGNET -> CachedBuffers.partial(halfMagnet, state.blockState);
				case ROPE -> buildRope(state);
				case HALF_ROPE -> CachedBuffers.partial(halfRope, state.blockState);
			};
			buffer.translate(0, -segment.offset(), 0)
				.light(segment.light());
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), buffer);
		}
	}

	protected abstract Axis getShaftAxis(T be);

	protected abstract PartialModel getCoil();

	protected abstract SpriteShiftEntry getCoilShift();

	/** Cuts a rope buffer. Runs during submission, so it reads the state and not the block entity. */
	protected abstract SuperByteBuffer buildRope(S state);

	/** Cuts a magnet buffer. Runs during submission, so it reads the state and not the block entity. */
	protected abstract SuperByteBuffer buildMagnet(S state);

	protected abstract float getOffset(T be, float partialTicks);

	protected abstract boolean isRunning(T be);

	@Override
	protected BlockState getRenderedBlockState(T be) {
		return shaft(getShaftAxis(be));
	}

	protected SuperByteBuffer getRotatedCoil(S state) {
		return CachedBuffers.partialFacing(getCoil(), state.blockState, state.coilFacing);
	}

	public static SuperByteBuffer scrollCoil(SuperByteBuffer sbb, SpriteShiftEntry coilShift, float offset,
		float speedModifier) {
		if (offset == 0)
			return sbb;
		float spriteSize = coilShift.getTarget()
			.getV1()
			- coilShift.getTarget()
				.getV0();
		offset *= speedModifier / 2;
		double coilScroll = -(offset + 3 / 16f) - Math.floor((offset + 3 / 16f) * -2) / 2;
		return sbb.shiftUVScrolling(coilShift, (float) coilScroll * spriteSize);
	}

	@Override
	public int getViewDistance() {
		return AllConfigs.server().kinetics.maxRopeLength.get();
	}

}
