package com.simibubi.create.content.fluids.tank;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.animation.LerpedFloat;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class FluidTankRenderer extends SafeBlockEntityRenderer<FluidTankBlockEntity, FluidTankRenderer.State> {

	/**
	 * A tank draws one of two things, never both: the fluid behind its window, or the boiler gauges.
	 *
	 * The fluid stack is copied rather than referenced. The tank keeps filling and draining on the game
	 * thread while the frame is being drawn, and a render state is meant to be a still of one moment.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public boolean drawFluid;
		public FluidStack fluid = FluidStack.EMPTY;
		public float xMin, xMax, yMin, yMax, zMin, zMax;
		public float verticalOffset;

		public boolean drawBoiler;
		public float width;
		public float gaugeProgress;
		public final boolean[] occludedDirections = new boolean[4];
	}

	public FluidTankRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FluidTankBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.drawFluid = false;
		state.drawBoiler = false;

		if (!be.isController())
			return;
		if (!be.window) {
			if (be.boiler.isActive())
				extractBoiler(be, state, partialTicks);
			return;
		}

		LerpedFloat fluidLevel = be.getFluidLevel();
		if (fluidLevel == null)
			return;

		float capHeight = 1 / 4f;
		float tankHullWidth = 1 / 16f + 1 / 128f;
		float minPuddleHeight = 1 / 16f;
		float totalHeight = be.height - 2 * capHeight - minPuddleHeight;

		float level = fluidLevel.getValue(partialTicks);
		if (level < 1 / (512f * totalHeight))
			return;
		float clampedLevel = Mth.clamp(level * totalHeight, 0, totalHeight);

		FluidTank tank = be.tankInventory;
		FluidStack fluidStack = tank.getFluid();

		if (fluidStack.isEmpty())
			return;

		boolean top = fluidStack.getFluid()
			.getFluidType()
			.isLighterThanAir();

		float xMin = tankHullWidth;
		float xMax = xMin + be.width - 2 * tankHullWidth;
		float yMin = totalHeight + capHeight + minPuddleHeight - clampedLevel;
		float yMax = yMin + clampedLevel;

		if (top) {
			yMin += totalHeight - clampedLevel;
			yMax += totalHeight - clampedLevel;
		}

		float zMin = tankHullWidth;
		float zMax = zMin + be.width - 2 * tankHullWidth;

		state.drawFluid = true;
		state.fluid = fluidStack.copy();
		state.xMin = xMin;
		state.xMax = xMax;
		state.yMin = yMin;
		state.yMax = yMax;
		state.zMin = zMin;
		state.zMax = zMax;
		state.verticalOffset = clampedLevel - totalHeight;
	}

	private void extractBoiler(FluidTankBlockEntity be, State state, float partialTicks) {
		state.drawBoiler = true;
		state.width = be.width;
		state.gaugeProgress = be.boiler.gauge.getValue(partialTicks);
		for (Direction d : Iterate.horizontalDirections)
			state.occludedDirections[d.get2DDataValue()] = be.boiler.occludedDirections[d.get2DDataValue()];
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.drawBoiler) {
			submitBoiler(state, ms, collector);
			return;
		}
		if (!state.drawFluid)
			return;

		ms.pushPose();
		ms.translate(0, state.verticalOffset, 0);
		FluidRenderHelper.submitFluidBox(collector.order(0), state.fluid, state.xMin, state.yMin, state.zMin,
			state.xMax, state.yMax, state.zMax, ms, state.lightCoords, false, true);
		ms.popPose();
	}

	protected void submitBoiler(State state, PoseStack ms, SubmitNodeCollector collector) {
		ms.pushPose();
		var msr = TransformStack.of(ms);
		msr.translate(state.width / 2f, 0.5, state.width / 2f);

		float dialPivotY = 6f / 16;
		float dialPivotZ = 8f / 16;
		float progress = state.gaugeProgress;

		for (Direction d : Iterate.horizontalDirections) {
			if (state.occludedDirections[d.get2DDataValue()])
				continue;
			ms.pushPose();
			float yRot = -d.toYRot() - 90;
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.partial(AllPartialModels.BOILER_GAUGE, state.blockState)
					.rotateYDegrees(yRot)
					.uncenter()
					.translate(state.width / 2f - 6 / 16f, 0, 0)
					.light(state.lightCoords));
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.partial(AllPartialModels.BOILER_GAUGE_DIAL, state.blockState)
					.rotateYDegrees(yRot)
					.uncenter()
					.translate(state.width / 2f - 6 / 16f, 0, 0)
					.translate(0, dialPivotY, dialPivotZ)
					.rotateXDegrees(-145 * progress + 90)
					.translate(0, -dialPivotY, -dialPivotZ)
					.light(state.lightCoords));
			ms.popPose();
		}

		ms.popPose();
	}

	/**
	 * Tanks draw from their controller, whose geometry reaches well past its own block, so the whole
	 * multiblock has to keep drawing once the controller leaves the frustum.
	 *
	 * 26.1.2 made this a property of the renderer rather than of one block entity, so the old
	 * {@code isController()} test cannot be asked here any more. Answering yes for every tank matches what
	 * the old code drew: a tank that is not the controller leaves {@code extractSafe} immediately and
	 * emits nothing, on or off screen.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

}
