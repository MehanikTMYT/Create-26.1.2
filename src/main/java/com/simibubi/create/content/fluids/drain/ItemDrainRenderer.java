package com.simibubi.create.content.fluids.drain;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.TankSegment;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;

public class ItemDrainRenderer extends SmartBlockEntityRenderer<ItemDrainBlockEntity, ItemDrainRenderer.State> {

	/**
	 * The item rolling across the drain, the fluid in its tank, and the fluid being squeezed out.
	 *
	 * Both fluid stacks are copied: the drain keeps working while the frame is drawn, and the squeezed
	 * one is produced by a simulated empty, which must not be run from submission.
	 */
	public static class State extends SmartBlockEntityRenderState {
		// -- tank --
		public boolean drawTank;
		public FluidStack tankFluid = FluidStack.EMPTY;
		public float tankYOffset;

		// -- squeezed stream --
		public boolean drawStream;
		public FluidStack streamFluid = FluidStack.EMPTY;
		public AABB streamBox = new AABB(0, 0, 0, 0, 0, 0);

		// -- item --
		public final RenderedItem item = new RenderedItem();
		public Vec3 offset = Vec3.ZERO;
		public float sideOffset;
		public boolean alongX;
		public boolean upright;
		public float verticalAngle;
		public Direction.Axis insertedAxis = Direction.Axis.X;
		public float uprightYRot;
		public int stackCount;
	}

	private final ItemModelResolver itemModelResolver;

	public ItemDrainRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(ItemDrainBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		extractFluid(be, state, partialTicks);
		extractItem(be, state, partialTicks, cameraPosition);
	}

	private void extractItem(ItemDrainBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.item.clear();

		TransportedItemStack transported = be.heldItem;
		if (transported == null)
			return;

		Direction insertedFrom = transported.insertedFrom;
		if (!insertedFrom.getAxis()
			.isHorizontal())
			return;

		float offset = Mth.lerp(partialTicks, transported.prevBeltPosition, transported.beltPosition);
		float sideOffset = Mth.lerp(partialTicks, transported.prevSideOffset, transported.sideOffset);

		Vec3 offsetVec = Vec3.atLowerCornerOf(insertedFrom.getOpposite()
			.getUnitVec3i())
			.scale(.5f - offset);

		boolean alongX = insertedFrom.getClockWise()
			.getAxis() == Direction.Axis.X;

		ItemStack itemStack = transported.stack;
		state.item.resolve(itemModelResolver, itemStack, be.getLevel(), ItemDisplayContext.FIXED, 0);
		if (!state.item.present)
			return;

		state.offset = offsetVec;
		state.alongX = alongX;
		state.sideOffset = alongX ? sideOffset : -sideOffset;
		state.stackCount = (int) (Mth.log2((int) (itemStack.getCount()))) / 2;
		state.upright = BeltHelper.isItemUpright(itemStack);
		state.insertedAxis = insertedFrom.getAxis();

		int positive = insertedFrom.getAxisDirection()
			.getStep();
		state.verticalAngle = positive * offset * 360;

		if (!state.upright)
			return;

		Vec3 itemPosition = VecHelper.getCenterOf(be.getBlockPos());
		Vec3 vectorForOffset = itemPosition.add(offsetVec);
		Vec3 diff = vectorForOffset.subtract(cameraPosition);
		if (state.insertedAxis != Direction.Axis.X)
			diff = VecHelper.rotate(diff, state.verticalAngle, Direction.Axis.X);
		if (state.insertedAxis != Direction.Axis.Z)
			diff = VecHelper.rotate(diff, -state.verticalAngle, Direction.Axis.Z);
		state.uprightYRot = (float) Mth.atan2(diff.z, -diff.x);
	}

	private void extractFluid(ItemDrainBlockEntity be, State state, float partialTicks) {
		state.drawTank = false;
		state.drawStream = false;

		SmartFluidTankBehaviour tank = be.internalTank;
		if (tank == null)
			return;

		TankSegment primaryTank = tank.getPrimaryTank();
		FluidStack fluidStack = primaryTank.getRenderedFluid();
		float level = primaryTank.getFluidLevel()
			.getValue(partialTicks);

		if (!fluidStack.isEmpty() && level != 0) {
			state.drawTank = true;
			state.tankFluid = fluidStack.copy();
			state.tankYOffset = (7 / 16f) * level;
		}

		ItemStack heldItemStack = be.getHeldItemStack();
		if (heldItemStack.isEmpty())
			return;

		FluidStack fluidStack2 = GenericItemEmptying.emptyItem(be.getLevel(), heldItemStack, true)
			.getFirst();
		if (fluidStack2.isEmpty()) {
			if (fluidStack.isEmpty())
				return;
			fluidStack2 = fluidStack;
		}

		int processingTicks = be.processingTicks;
		float processingPT = be.processingTicks - partialTicks;
		float processingProgress = Mth.clamp(1 - (processingPT - 5) / 10, 0, 1);

		if (processingTicks == -1)
			return;

		float radius = (float) (Math.pow(((2 * processingProgress) - 1), 2) - 1);
		state.drawStream = true;
		state.streamFluid = fluidStack2.copy();
		state.streamBox = new AABB(0.5, 1.0, 0.5, 0.5, 0.25, 0.5).inflate(radius / 32f);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);
		submitFluid(state, ms, collector);
		submitItem(state, ms, collector);
	}

	private void submitFluid(State state, PoseStack ms, SubmitNodeCollector collector) {
		if (state.drawTank) {
			float yMin = 5f / 16f;
			float min = 2f / 16f;
			float max = min + (12 / 16f);
			ms.pushPose();
			ms.translate(0, state.tankYOffset, 0);
			FluidRenderHelper.submitFluidBox(collector.order(0), state.tankFluid, min, yMin - state.tankYOffset, min,
				max, yMin, max, ms, state.lightCoords, false, false);
			ms.popPose();
		}

		if (!state.drawStream)
			return;

		AABB bb = state.streamBox;
		FluidRenderHelper.submitFluidBox(collector.order(0), state.streamFluid, (float) bb.minX, (float) bb.minY,
			(float) bb.minZ, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, ms, state.lightCoords, true, false);
	}

	private void submitItem(State state, PoseStack ms, SubmitNodeCollector collector) {
		if (!state.item.present)
			return;

		var msr = TransformStack.of(ms);
		boolean blockItem = state.item.blockItem;
		Random r = new Random(0);

		ms.pushPose();
		ms.translate(.5f, 15 / 16f, .5f);
		msr.nudge(0);
		ms.translate(state.offset.x, state.offset.y, state.offset.z);
		ms.translate(state.alongX ? state.sideOffset : 0, 0, state.alongX ? 0 : state.sideOffset);

		if (state.upright)
			ms.translate(0, 3 / 32d, 0);

		if (state.insertedAxis != Direction.Axis.X)
			msr.rotateXDegrees(state.verticalAngle);
		if (state.insertedAxis != Direction.Axis.Z)
			msr.rotateZDegrees(-state.verticalAngle);

		if (state.upright) {
			ms.mulPose(Axis.YP.rotation((float) (state.uprightYRot - Math.PI / 2)));
			ms.translate(0, 0, -1 / 16f);
		}

		for (int i = 0; i <= state.stackCount; i++) {
			ms.pushPose();
			if (blockItem)
				ms.translate(r.nextFloat() * .0625f * i, 0, r.nextFloat() * .0625f * i);
			ms.scale(.5f, .5f, .5f);
			if (!blockItem && !state.upright)
				msr.rotateXDegrees(90);
			state.item.submit(ms, collector, state.lightCoords);
			ms.popPose();

			if (!state.upright) {
				if (!blockItem)
					msr.rotateYDegrees(10);
				ms.translate(0, blockItem ? 1 / 64d : 1 / 16d, 0);
			} else
				ms.translate(0, 0, -1 / 16f);
		}

		ms.popPose();
	}

}
