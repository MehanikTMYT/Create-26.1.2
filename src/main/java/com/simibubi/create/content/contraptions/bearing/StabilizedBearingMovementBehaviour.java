package com.simibubi.create.content.contraptions.bearing;

import org.jetbrains.annotations.Nullable;

import org.joml.Quaternionf;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.OrientedContraptionEntity;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorVisual;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class StabilizedBearingMovementBehaviour implements MovementBehaviour {

	@Override
	public ItemStack canBeDisabledVia(MovementContext context) {
		return null;
	}

	@Override
	public boolean disableBlockEntityRendering() {
		return true;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public ActorRenderState extractRenderState(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		// Flywheel owns this top when visualisation is on.
		if (VisualizationManager.supportsVisualization(context.world))
			return null;

		StabilizedBearingActorState state = new StabilizedBearingActorState();
		state.frame = frame;
		state.blockState = context.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);

		Direction facing = context.state.getValue(BlockStateProperties.FACING);
		float angle = getCounterRotationAngle(context, facing, frame.partialTicks()) * facing.getAxisDirection()
			.getStep();

		// The orientation is resolved to a single quaternion here, never left to be recomputed later:
		// the counter-rotation angle is read off the parent bearing, which is still turning.
		Quaternionf rotation = Axis.of(facing.step())
			.rotationDegrees(angle);
		rotation.mul(BearingVisual.getBlockStateOrientation(facing));
		state.orientation = rotation;
		return state;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void submitInContraption(ActorRenderState state, PoseStack ms, SubmitNodeCollector collector) {
		if (!(state instanceof StabilizedBearingActorState bearing))
			return;
		SuperByteBuffer superBuffer = CachedBuffers.deferredPartial(AllPartialModels.BEARING_TOP, bearing.blockState);
		superBuffer.transform(bearing.frame.model());
		superBuffer.rotateCentered(bearing.orientation);
		superBuffer.light(bearing.lightCoords)
			.useLevelLight(bearing.frame.levelLight(), bearing.frame.lightTransform());
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superBuffer);
	}

	/** @see #extractRenderState */
	public static class StabilizedBearingActorState extends ActorRenderState {
		/** Never null on a drawn path: it is built during extraction, identity-free. */
		public Quaternionf orientation = new Quaternionf();
	}

	@Nullable
	@Override
	public ActorVisual createVisual(VisualizationContext visualizationContext, VirtualRenderWorld simulationWorld,
									MovementContext movementContext) {
		return new StabilizedBearingVisual(visualizationContext, simulationWorld, movementContext);
	}

	static float getCounterRotationAngle(MovementContext context, Direction facing, float renderPartialTicks) {
		if (!context.contraption.canBeStabilized(facing, context.localPos))
			return 0;

		float offset = 0;
		Direction.Axis axis = facing.getAxis();
		AbstractContraptionEntity entity = context.contraption.entity;

		if (entity instanceof ControlledContraptionEntity controlledCE) {
			if (context.contraption.canBeStabilized(facing, context.localPos))
				offset = -controlledCE.getAngle(renderPartialTicks);

		} else if (entity instanceof OrientedContraptionEntity orientedCE) {
			if (axis.isVertical())
				offset = -orientedCE.getViewYRot(renderPartialTicks);
			else {
				if (orientedCE.isInitialOrientationPresent() && orientedCE.getInitialOrientation()
					.getAxis() == axis)
					offset = -orientedCE.getViewXRot(renderPartialTicks);
			}
		}
		return offset;
	}

}
