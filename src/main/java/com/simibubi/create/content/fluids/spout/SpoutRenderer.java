package com.simibubi.create.content.fluids.spout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.TankSegment;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;

public class SpoutRenderer extends SafeBlockEntityRenderer<SpoutBlockEntity, SpoutRenderer.State> {

	static final PartialModel[] BITS =
		{ AllPartialModels.SPOUT_TOP, AllPartialModels.SPOUT_MIDDLE, AllPartialModels.SPOUT_BOTTOM };

	/**
	 * The fluid in the spout's tank, the stream it is pouring, and how far the nozzle has squeezed.
	 *
	 * The stack is copied: the tank keeps filling and draining while the frame is drawn.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public FluidStack fluid = FluidStack.EMPTY;

		public boolean drawTank;
		public boolean lighterThanAir;
		public float tankYOffset;
		public float tankTranslate;

		public boolean drawStream;
		public AABB streamBox = new AABB(0, 0, 0, 0, 0, 0);

		public float squeeze;
	}

	public SpoutRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(SpoutBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.drawTank = false;
		state.drawStream = false;
		state.squeeze = 0;

		SmartFluidTankBehaviour tank = be.tank;
		if (tank == null)
			return;

		TankSegment primaryTank = tank.getPrimaryTank();
		FluidStack fluidStack = primaryTank.getRenderedFluid();
		float level = primaryTank.getFluidLevel()
			.getValue(partialTicks);

		state.fluid = fluidStack.copy();

		if (!fluidStack.isEmpty() && level != 0) {
			boolean top = fluidStack.getFluid()
				.getFluidType()
				.isLighterThanAir();
			level = Math.max(level, 0.175f);
			float min = 2.5f / 16f;
			float max = min + (11 / 16f);
			float yOffset = (11 / 16f) * level;

			state.drawTank = true;
			state.lighterThanAir = top;
			state.tankYOffset = yOffset;
			state.tankTranslate = top ? max - min : yOffset;
		}

		int processingTicks = be.processingTicks;
		float processingPT = processingTicks - partialTicks;
		float processingProgress = Mth.clamp(1 - (processingPT - 5) / 10, 0, 1);

		float radius = 0;
		if (!fluidStack.isEmpty() && processingTicks != -1) {
			radius = (float) (Math.pow(((2 * processingProgress) - 1), 2) - 1);
			state.drawStream = true;
			state.streamBox = new AABB(0.5, 0.0, 0.5, 0.5, -1.2, 0.5).inflate(radius / 32f);
		}

		float squeeze = radius;
		if (processingPT < 0)
			squeeze = 0;
		else if (processingPT < 2)
			squeeze = Mth.lerp(processingPT / 2f, 0, -1);
		else if (processingPT < 10)
			squeeze = -1;
		state.squeeze = squeeze;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.drawTank) {
			float min = 2.5f / 16f;
			float max = min + (11 / 16f);
			ms.pushPose();
			ms.translate(0, state.tankTranslate, 0);
			FluidRenderHelper.submitFluidBox(collector.order(0), state.fluid, min, min - state.tankYOffset, min, max,
				min, max, ms, state.lightCoords, false, true);
			ms.popPose();
		}

		if (state.drawStream) {
			AABB bb = state.streamBox;
			FluidRenderHelper.submitFluidBox(collector.order(0), state.fluid, (float) bb.minX, (float) bb.minY,
				(float) bb.minZ, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, ms, state.lightCoords, true, true);
		}

		ms.pushPose();
		for (PartialModel bit : BITS) {
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
				CachedBuffers.partial(bit, state.blockState)
					.light(state.lightCoords));
			ms.translate(0, -3 * state.squeeze / 32f, 0);
		}
		ms.popPose();
	}

}
