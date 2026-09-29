package com.simibubi.create.content.contraptions.actors.trainControls;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class ControlsRenderer {

	/**
	 * The train controls as mounted on a carriage.
	 *
	 * <p>The lever angles are handed in rather than read: the behaviour steps them each frame against
	 * live input, so they are already resolved by the time this runs.
	 */
	public static ControlsActorState extract(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame, float equipAnimation, float firstLever, float secondLever) {
		ControlsActorState state = new ControlsActorState();
		state.frame = frame;
		state.blockState = context.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.horizontalAngle = 180 + AngleHelper.horizontalAngle(context.state.getValue(ControlsBlock.FACING));
		state.yOffset = Mth.lerp(equipAnimation * equipAnimation, -0.15f, 0.05f);
		state.firstLeverAngle = Mth.clamp(firstLever * 70 - 25, -45, 45);
		state.secondLeverAngle = Mth.clamp(secondLever * 15, -45, 45);
		return state;
	}

	public static void submit(ControlsActorState state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer cover = CachedBuffers.deferredPartial(AllPartialModels.TRAIN_CONTROLS_COVER, state.blockState);
		cover.transform(state.frame.model())
			.center()
			.rotateYDegrees(state.horizontalAngle)
			.uncenter()
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), cover);

		for (boolean first : Iterate.trueAndFalse) {
			float vAngle = first ? state.firstLeverAngle : state.secondLeverAngle;
			// A fresh stack and a fresh buffer per lever: both are consumed by the submission.
			PoseStack local = state.frame.toPoseStack();
			TransformStack.of(local)
				.center()
				.rotateYDegrees(state.horizontalAngle)
				.translate(0, 4 / 16f, 4 / 16f)
				.rotateXDegrees(vAngle - 45)
				.translate(0, state.yOffset, 0)
				.rotateXDegrees(45)
				.uncenter()
				.translate(0, -6 / 16f, -3 / 16f)
				.translate(first ? 0 : 6 / 16f, 0, 0);

			SuperByteBuffer lever = CachedBuffers.deferredPartial(AllPartialModels.TRAIN_CONTROLS_LEVER, state.blockState);
			lever.transform(local)
				.light(state.lightCoords)
				.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), lever);
		}
	}

	/** @see #extract */
	public static class ControlsActorState extends ActorRenderState {
		public float horizontalAngle;
		public double yOffset;
		public float firstLeverAngle;
		public float secondLeverAngle;
	}

}
