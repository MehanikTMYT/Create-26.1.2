package com.simibubi.create.content.logistics.depot;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the items lying on a depot, and lends that routine to everything else with a flat surface.
 *
 * Stations, ejectors and table cloths all call in here rather than repeating the layout, so this class
 * is migrated first and its two static halves - {@code extract} and {@code submit} - are what the other
 * three consume.
 */
public class DepotRenderer extends SafeBlockEntityRenderer<DepotBlockEntity, DepotRenderer.State> {

	/** A plain depot holds nothing but its items. */
	public static class State extends com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState {
		public final DepotItems items = new DepotItems();
	}


	private final ItemModelResolver itemModelResolver;

	public DepotRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(DepotBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		extractItemsOf(be, state.items, partialTicks, cameraPosition, be.depotBehaviour, itemModelResolver);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		submitItemsOf(state.items, ms, collector, state.lightCoords);
	}

	/**
	 * Collects every item a depot behaviour is holding.
	 *
	 * The old routine walked the behaviour's incoming list and output buffer mid-draw, briefly adding the
	 * held item to the incoming list and taking it out again. That walk is unchanged; only its timing is.
	 */
	public static void extractItemsOf(SmartBlockEntity be, DepotItems items, float partialTicks,
		Vec3 cameraPosition, DepotBehaviour depotBehaviour, ItemModelResolver resolver) {

		items.clear();

		TransportedItemStack transported = depotBehaviour.heldItem;
		Vec3 itemPosition = VecHelper.getCenterOf(be.getBlockPos());
		Level level = be.getLevel();

		if (transported != null)
			depotBehaviour.incoming.add(transported);

		// Items still travelling in
		for (TransportedItemStack tis : depotBehaviour.incoming) {
			DepotItems.Placed placed = items.next();
			placed.nudgeSeed = 0;

			float offset = Mth.lerp(partialTicks, tis.prevBeltPosition, tis.beltPosition);
			float sideOffset = Mth.lerp(partialTicks, tis.prevSideOffset, tis.sideOffset);

			if (tis.insertedFrom.getAxis()
				.isHorizontal()) {
				Vec3 offsetVec = Vec3.atLowerCornerOf(tis.insertedFrom.getOpposite()
					.getUnitVec3i())
					.scale(.5f - offset);
				boolean alongX = tis.insertedFrom.getClockWise()
					.getAxis() == Direction.Axis.X;
				if (!alongX)
					sideOffset *= -1;
				placed.offsetX = offsetVec.x + (alongX ? sideOffset : 0);
				placed.offsetZ = offsetVec.z + (alongX ? 0 : sideOffset);
			}

			extractItem(resolver, tis.stack, level, itemPosition, cameraPosition, tis.angle, 0, true, 0, false,
				placed.item);
		}

		if (transported != null)
			depotBehaviour.incoming.remove(transported);

		// Items waiting in the processing output slots
		for (int i = 0; i < depotBehaviour.processingOutputBuffer.getSlots(); i++) {
			ItemStack stack = depotBehaviour.processingOutputBuffer.getStackInSlot(i);
			if (stack.isEmpty())
				continue;

			DepotItems.Placed placed = items.next();
			placed.nudgeSeed = i;
			placed.slotIndex = i;

			boolean renderUpright = BeltHelper.isItemUpright(stack);
			Random r = new Random(i + 1);
			int angle = (int) (360 * r.nextFloat());

			extractItem(resolver, stack, level, itemPosition, cameraPosition,
				renderUpright ? angle + 90 : angle, i + 1, true, 1, false, placed.item);
		}
	}

	/** Places what {@link #extractItemsOf} collected. */
	public static void submitItemsOf(DepotItems items, PoseStack ms, SubmitNodeCollector collector,
		int light) {

		var msr = TransformStack.of(ms);
		ms.pushPose();
		ms.translate(.5f, 15 / 16f, .5f);

		for (DepotItems.Placed placed : items.active()) {
			ms.pushPose();
			msr.nudge(placed.nudgeSeed);

			if (placed.slotIndex < 0) {
				ms.translate(placed.offsetX, 0, placed.offsetZ);
			} else {
				msr.rotateYDegrees(360 / 8f * placed.slotIndex);
				ms.translate(.35f, 0, 0);
				if (placed.item.upright)
					msr.rotateYDegrees(-(360 / 8f * placed.slotIndex));
			}

			submitItem(placed.item, ms, collector, light);
			ms.popPose();
		}

		ms.popPose();
	}

	/**
	 * Resolves one item and records how it should sit.
	 *
	 * {@code blockItem} used to come from the baked model's {@code isGui3d()}; it is
	 * {@link com.simibubi.create.foundation.blockEntity.renderer.RenderedItem#blockItem} now, from the
	 * same {@code guiLight} flag, so every placement below it is unchanged.
	 */
	public static void extractItem(ItemModelResolver resolver, ItemStack itemStack, Level level, Vec3 itemPosition,
		Vec3 cameraPosition, int angle, long randomSeed, boolean hasRandom, int randomSkips, boolean alwaysUpright,
		DepotItemRenderState out) {

		out.clear();
		out.item.resolve(resolver, itemStack, level, ItemDisplayContext.FIXED, 0);
		if (!out.item.present)
			return;

		out.angle = angle;
		out.randomSeed = randomSeed;
		out.hasRandom = hasRandom;
		out.randomSkips = randomSkips;
		out.alwaysUpright = alwaysUpright;
		out.stackCount = Mth.log2(itemStack.getCount()) / 2;
		out.upright = BeltHelper.isItemUpright(itemStack);
		out.isPackage = PackageItem.isPackage(itemStack);

		Vec3 diff = itemPosition.subtract(cameraPosition);
		out.uprightYRot = (float) (Mth.atan2(diff.x, diff.z) + Math.PI);
	}

	/**
	 * Places one resolved item, stacked copies and all.
	 *
	 * The same {@code ItemStackRenderState} is submitted once per copy. That is safe where a
	 * {@code SuperByteBuffer} would not be: submitting an item copies the pose and reads the resolved
	 * layers without consuming them, so the state survives being drawn.
	 */
	public static void submitItem(DepotItemRenderState state, PoseStack ms, SubmitNodeCollector collector,
		int light) {

		if (!state.item.present)
			return;

		var msr = TransformStack.of(ms);
		boolean blockItem = state.item.blockItem;
		boolean renderUpright = state.upright || state.alwaysUpright && !blockItem;

		Random r = null;
		if (state.hasRandom) {
			r = new Random(state.randomSeed);
			for (int skip = 0; skip < state.randomSkips; skip++)
				r.nextFloat();
		}

		ms.pushPose();
		msr.rotateYDegrees(state.angle);

		if (renderUpright) {
			ms.mulPose(Axis.YP.rotation(state.uprightYRot));
			ms.translate(0, 3 / 32d, -1 / 16f);
		}

		for (int i = 0; i <= state.stackCount; i++) {
			ms.pushPose();
			if (blockItem && r != null)
				ms.translate(r.nextFloat() * .0625f * i, 0, r.nextFloat() * .0625f * i);

			if (state.isPackage && !state.alwaysUpright) {
				ms.translate(0, 4 / 16f, 0);
				ms.scale(1.5f, 1.5f, 1.5f);
			} else if (blockItem && state.alwaysUpright) {
				ms.translate(0, 1 / 16f, 0);
				ms.scale(.755f, .755f, .755f);
			} else
				ms.scale(.5f, .5f, .5f);

			if (!blockItem && !renderUpright) {
				ms.translate(0, -3 / 16f, 0);
				msr.rotateXDegrees(90);
			}
			state.item.submit(ms, collector, light);
			ms.popPose();

			if (!renderUpright) {
				if (!blockItem)
					msr.rotateYDegrees(10);
				ms.translate(0, blockItem ? 1 / 64d : 1 / 16d, 0);
			} else
				ms.translate(0, 0, -1 / 16f);
		}

		ms.popPose();
	}

}
