package com.simibubi.create.content.contraptions.actors.roller;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.actors.harvester.HarvesterRenderer;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class RollerRenderer extends SmartBlockEntityRenderer<RollerBlockEntity, RollerRenderer.State> {

	/** Which way the roller faces and how far its wheel has turned. */
	public static class State extends com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState {
		public Direction facing = Direction.NORTH;
		public float wheelAngle;
	}

	@Override
	public State createRenderState() {
		return new State();
	}


	public RollerRenderer(Context context) {
		super(context);
	}

	@Override
	protected void extractSafe(RollerBlockEntity be, State state, float partialTicks,
		net.minecraft.world.phys.Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		state.facing = be.getBlockState()
			.getValue(RollerBlock.FACING);
		state.wheelAngle = HarvesterRenderer.bladeAngle(be.getLevel(), be.getAnimatedSpeed());
	}

	@Override
	protected void submitSafe(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector,
		net.minecraft.client.renderer.state.level.CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		Direction facing = state.facing;

		ms.pushPose();
		ms.translate(0, -0.25, 0);
		SuperByteBuffer superBuffer = CachedBuffers.partial(AllPartialModels.ROLLER_WHEEL, state.blockState);
		superBuffer.translate(Vec3.atLowerCornerOf(facing.getUnitVec3i())
			.scale(17 / 16f));
		HarvesterRenderer.transform(facing, superBuffer, state.wheelAngle, Vec3.ZERO);
		superBuffer.translate(0, -.5, .5)
			.rotateYDegrees(90)
			.light(state.lightCoords);
		com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
			RenderTypes.cutoutMovingBlock(), superBuffer);
		ms.popPose();

		com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
			RenderTypes.cutoutMovingBlock(),
			CachedBuffers.partial(AllPartialModels.ROLLER_FRAME, state.blockState)
				.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing) + 180), Direction.UP)
				.light(state.lightCoords));
	}

	/**
	 * The roller as it is mounted on a contraption: a spinning wheel and a static frame.
	 *
	 * <p>The wheel's angle is resolved here for the same reason the harvester's is - it shares that
	 * clock. The sign of the speed is part of it: a roller driven backwards along its own facing spins
	 * the other way, and which way that is depends on live motion.
	 */
	public static RollerActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		RollerActorState state = new RollerActorState();
		BlockState blockState = context.state;
		state.frame = frame;
		state.blockState = blockState;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.facing = blockState.getValue(HORIZONTAL_FACING);

		float speed = (float) (!VecHelper.isVecPointingTowards(context.relativeMotion, state.facing.getOpposite())
			? context.getAnimationSpeed()
			: -context.getAnimationSpeed());
		if (context.contraption.stalled)
			speed = 0;
		state.wheelAngle = HarvesterRenderer.bladeAngle(context.world, speed);
		return state;
	}

	public static void submitInContraption(RollerActorState state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer wheel = CachedBuffers.deferredPartial(AllPartialModels.ROLLER_WHEEL, state.blockState);
		wheel.transform(state.frame.model())
			.translate(Vec3.atLowerCornerOf(state.facing.getUnitVec3i())
				.scale(17 / 16f));
		HarvesterRenderer.transform(state.facing, wheel, state.wheelAngle, Vec3.ZERO);

		// The wheel sits a quarter block lower than the frame; the old code expressed that by pushing
		// the shared view-projection stack. A local stack does the same without a pop to forget.
		PoseStack lowered = new PoseStack();
		lowered.last()
			.set(ms.last());
		lowered.translate(0, -.25, 0);

		wheel.translate(0, -.5, .5)
			.rotateYDegrees(90)
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
		SuperBufferSubmit.submit(collector, lowered, RenderTypes.cutoutMovingBlock(), wheel);

		// A second, freshly built buffer: renderInto resets one, so the frame may not reuse the wheel's.
		SuperByteBuffer rollerFrame = CachedBuffers.deferredPartial(AllPartialModels.ROLLER_FRAME, state.blockState);
		rollerFrame.transform(state.frame.model())
			.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(state.facing) + 180), Direction.UP)
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
		SuperBufferSubmit.submit(collector, lowered, RenderTypes.cutoutMovingBlock(), rollerFrame);
	}

	/** @see #extractInContraption */
	public static class RollerActorState extends ActorRenderState {
		public Direction facing = Direction.NORTH;
		public float wheelAngle;
	}

}
