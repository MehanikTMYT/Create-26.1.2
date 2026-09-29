package com.simibubi.create.content.contraptions.actors.harvester;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import com.simibubi.create.foundation.animation.AnimationTime;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class HarvesterRenderer
	extends SafeBlockEntityRenderer<HarvesterBlockEntity, HarvesterRenderer.State> {

	/** The blade's angle for this frame, and which way the harvester faces. */
	public static class State extends com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState {
		public Direction facing = Direction.NORTH;
		public float angle;
	}


	private static final Vec3 PIVOT = new Vec3(0, 6, 9);

	public HarvesterRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(HarvesterBlockEntity be, State state, float partialTicks,
		net.minecraft.world.phys.Vec3 cameraPosition) {
		state.facing = be.getBlockState()
			.getValue(HarvesterBlock.FACING);
		state.angle = bladeAngle(be.getLevel(), be.getAnimatedSpeed());
	}

	@Override
	protected void submitSafe(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector,
		net.minecraft.client.renderer.state.level.CameraRenderState camera) {
		SuperByteBuffer superBuffer = CachedBuffers.partial(AllPartialModels.HARVESTER_BLADE, state.blockState);
		transform(state.facing, superBuffer, state.angle, PIVOT);
		superBuffer.light(state.lightCoords);
		com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
			RenderTypes.cutoutMovingBlock(), superBuffer);
	}

	/**
	 * The harvester blade as it is mounted on a contraption.
	 *
	 * <p>Unlike the drill, the angle is resolved here rather than at draw time: this blade's clock is
	 * {@code AnimationTime.getRenderTime(level)}, which needs a level, and the level is exactly the
	 * thing that must not travel into submission. Extraction and submission run in the same frame, so
	 * reading the clock a few microseconds earlier changes nothing.
	 */
	public static HarvesterActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		HarvesterActorState state = new HarvesterActorState();
		BlockState blockState = context.state;
		state.frame = frame;
		state.blockState = blockState;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.facing = blockState.getValue(HORIZONTAL_FACING);

		float speed = (float) (!VecHelper.isVecPointingTowards(context.relativeMotion, state.facing.getOpposite())
			? context.getAnimationSpeed()
			: 0);
		if (context.contraption.stalled)
			speed = 0;
		state.angle = bladeAngle(context.world, speed);
		return state;
	}

	public static void submitInContraption(HarvesterActorState state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer superBuffer = CachedBuffers.deferredPartial(AllPartialModels.HARVESTER_BLADE, state.blockState);
		superBuffer.transform(state.frame.model());
		transform(state.facing, superBuffer, state.angle, PIVOT);
		superBuffer.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), superBuffer);
	}

	/** @see #extractInContraption */
	public static class HarvesterActorState extends ActorRenderState {
		public Direction facing = Direction.NORTH;
		public float angle;
	}

	/** The blade's angle for a frame. Reads the world clock, so it belongs to extraction. */
	public static float bladeAngle(Level world, float speed) {
		float time = AnimationTime.getRenderTime(world) / 20;
		return (time * speed) % 360;
	}

	/** Kept for the contraption pipeline, which still draws immediately and has a level in hand. */
	public static void transform(Level world, Direction facing, SuperByteBuffer superBuffer, float speed, Vec3 pivot) {
		transform(facing, superBuffer, bladeAngle(world, speed), pivot);
	}

	public static void transform(Direction facing, SuperByteBuffer superBuffer, float angle, Vec3 pivot) {
		float originOffset = 1 / 16f;
		Vec3 rotOffset = new Vec3(0, pivot.y * originOffset, pivot.z * originOffset);

		superBuffer.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing)), Direction.UP)
			.translate(rotOffset.x, rotOffset.y, rotOffset.z)
			.rotate(AngleHelper.rad(angle), Direction.WEST)
			.translate(-rotOffset.x, -rotOffset.y, -rotOffset.z);
	}
}
