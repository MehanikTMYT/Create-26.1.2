package com.simibubi.create.content.kinetics.drill;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class DrillRenderer extends KineticBlockEntityRenderer<DrillBlockEntity, KineticBlockEntityRenderState> {

	@Override
	public KineticBlockEntityRenderState createRenderState() {
		return new KineticBlockEntityRenderState();
	}


	public DrillRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(KineticBlockEntityRenderState state) {
		return CachedBuffers.partialFacing(AllPartialModels.DRILL_HEAD, state.renderedBlockState);
	}

	/**
	 * The drill head as it is mounted on a contraption.
	 *
	 * <p>Everything read here comes from {@link MovementContext}, which is mutable gameplay state, so
	 * all of it is reduced to values now. The rotation speed in particular is a decision, not a field:
	 * it depends on whether the contraption is stalled and on the drill's motion relative to its own
	 * facing, and both of those can change before the frame is drawn.
	 */
	public static DrillActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		DrillActorState state = new DrillActorState();
		state.frame = frame;
		state.blockState = context.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.facing = context.state.getValue(DrillBlock.FACING);
		state.speed = (float) (context.contraption.stalled
			|| !VecHelper.isVecPointingTowards(context.relativeMotion, state.facing.getOpposite()) ? 0
				: context.getAnimationSpeed());
		return state;
	}

	public static void submitInContraption(DrillActorState state, PoseStack ms, SubmitNodeCollector collector) {
		// The render time is read here rather than captured because it is a clock, not contraption
		// state: extraction and submission happen in the same frame and it reads the same value.
		float angle = (AnimationTickHolder.getRenderTime() / 20 * state.speed) % 360;

		SuperByteBuffer superBuffer = CachedBuffers.deferredPartial(AllPartialModels.DRILL_HEAD, state.blockState);
		superBuffer.transform(state.frame.model())
			.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(state.facing))
			.rotateXDegrees(AngleHelper.verticalAngle(state.facing))
			.rotateZDegrees(angle)
			.uncenter()
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superBuffer);
	}

	/** @see #extractInContraption */
	public static class DrillActorState extends ActorRenderState {
		public Direction facing = Direction.NORTH;
		public float speed;
	}

}
