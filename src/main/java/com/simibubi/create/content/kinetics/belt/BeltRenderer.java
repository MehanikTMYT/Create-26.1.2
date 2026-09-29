package com.simibubi.create.content.kinetics.belt;

import java.util.Random;
import java.util.function.Supplier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.ShadowRenderHelper;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.level.wrapper.WrappedLevel;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BeltRenderer extends SafeBlockEntityRenderer<BeltBlockEntity, BeltRenderState> {

	private final ItemModelResolver itemModelResolver;

	public BeltRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public BeltRenderState createRenderState() {
		return new BeltRenderState();
	}

	/**
	 * Case B: the old test was per-block, and answering yes for every belt only costs culling work.
	 *
	 * The old override answered {@code isController()}, because only a controller draws anything beyond
	 * its own block - the items strung out along the whole belt. A plain segment draws its surface and
	 * its pulley, both inside its own block, so including it in the off-screen set submits geometry that
	 * is outside the frustum either way. Nothing appears or disappears; the frame does slightly more work
	 * for belts that are not controllers.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(BeltBlockEntity be, BeltRenderState state, float partialTicks, Vec3 cameraPosition) {
		state.clear();

		if (!VisualizationManager.supportsVisualization(be.getLevel()))
			extractBelt(be, state, partialTicks);

		extractItems(be, state, partialTicks, cameraPosition);
	}

	private void extractBelt(BeltBlockEntity be, BeltRenderState state, float partialTicks) {
		BlockState blockState = be.getBlockState();
		if (!AllBlocks.BELT.has(blockState))
			return;

		BeltSlope beltSlope = blockState.getValue(BeltBlock.SLOPE);
		BeltPart part = blockState.getValue(BeltBlock.PART);
		Direction facing = blockState.getValue(BeltBlock.HORIZONTAL_FACING);
		AxisDirection axisDirection = facing.getAxisDirection();

		boolean downward = beltSlope == BeltSlope.DOWNWARD;
		boolean upward = beltSlope == BeltSlope.UPWARD;
		boolean diagonal = downward || upward;
		boolean start = part == BeltPart.START;
		boolean end = part == BeltPart.END;
		boolean sideways = beltSlope == BeltSlope.SIDEWAYS;
		boolean alongX = facing.getAxis() == Direction.Axis.X;

		state.drawBelt = true;
		state.diagonal = diagonal;
		state.yRot = AngleHelper.horizontalAngle(facing) + (upward ? 180 : 0) + (sideways ? 270 : 0);
		state.zRot = sideways ? 90 : 0;
		state.xRot = !diagonal && beltSlope != BeltSlope.HORIZONTAL ? 90 : 0;

		if (downward || beltSlope == BeltSlope.VERTICAL && axisDirection == AxisDirection.POSITIVE) {
			boolean b = start;
			start = end;
			end = b;
		}

		DyeColor color = be.color.orElse(null);
		float renderTick = AnimationTime.getRenderTime(be.getLevel());

		for (boolean bottom : Iterate.trueAndFalse) {
			BeltRenderState.Layer layer = state.addLayer();
			layer.partial = getBeltPartial(diagonal, start, end, bottom);
			layer.spriteShift = getSpriteShiftEntry(color, diagonal, bottom);

			// UV shift
			float speed = be.getSpeed();
			if (speed != 0 || be.color.isPresent()) {
				float time = renderTick * axisDirection.getStep();
				if (diagonal && (downward ^ alongX) || !sideways && !diagonal && alongX
					|| sideways && axisDirection == AxisDirection.NEGATIVE)
					speed = -speed;

				float scrollMult = diagonal ? 3f / 8f : 0.5f;

				float spriteSize = layer.spriteShift.getTarget()
					.getV1()
					- layer.spriteShift.getTarget()
						.getV0();

				double scroll = speed * time / (31.5 * 16) + (bottom ? 0.5 : 0.0);
				scroll = scroll - Math.floor(scroll);
				scroll = scroll * spriteSize * scrollMult;

				layer.scrolling = true;
				layer.scroll = (float) scroll;
			}

			// Diagonal belt do not have a separate bottom model
			if (diagonal)
				break;
		}

		if (!be.hasPulley())
			return;

		state.drawPulley = true;
		state.pulleyDirection = sideways ? Direction.UP
			: blockState.getValue(BeltBlock.HORIZONTAL_FACING)
				.getClockWise();
		state.pulleyAxis = KineticBlockEntityRenderer.getRotationAxisOf(be);
		state.pulleyAngle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), state.pulleyAxis);
		state.pulleyColor = KineticBlockEntityRenderer.getKineticColor(be);
	}

	private void extractItems(BeltBlockEntity be, BeltRenderState state, float partialTicks, Vec3 cameraPosition) {
		if (!be.isController())
			return;
		if (be.beltLength == 0)
			return;

		Direction beltFacing = be.getBeltFacing();
		Vec3i directionVec = beltFacing.getUnitVec3i();
		Vec3 beltStartOffset = Vec3.atLowerCornerOf(directionVec)
			.scale(-.5)
			.add(.5, 15 / 16f, .5);

		state.drawItems = true;
		state.beltStartOffset = beltStartOffset;

		BeltSlope slope = be.getBlockState()
			.getValue(BeltBlock.SLOPE);
		int verticality = slope == BeltSlope.DOWNWARD ? -1 : slope == BeltSlope.UPWARD ? 1 : 0;
		boolean slopeAlongX = beltFacing.getAxis() == Direction.Axis.X;
		boolean onContraption = be.getLevel() instanceof WrappedLevel;

		BeltInventory inventory = be.getInventory();
		for (TransportedItemStack transported : inventory.getTransportedItems())
			extractItem(be, state, partialTicks, cameraPosition, beltFacing, directionVec, slope, verticality,
				slopeAlongX, onContraption, transported, beltStartOffset);
		if (inventory.getLazyClientItem() != null)
			extractItem(be, state, partialTicks, cameraPosition, beltFacing, directionVec, slope, verticality,
				slopeAlongX, onContraption, inventory.getLazyClientItem(), beltStartOffset);
	}

	private void extractItem(BeltBlockEntity be, BeltRenderState state, float partialTicks, Vec3 cameraPosition,
		Direction beltFacing, Vec3i directionVec, BeltSlope slope, int verticality, boolean slopeAlongX,
		boolean onContraption, TransportedItemStack transported, Vec3 beltStartOffset) {

		Minecraft mc = Minecraft.getInstance();
		MutableBlockPos mutablePos = new MutableBlockPos();

		float offset = Mth.lerp(partialTicks, transported.prevBeltPosition, transported.beltPosition);
		float sideOffset = Mth.lerp(partialTicks, transported.prevSideOffset, transported.sideOffset);
		float verticalMovement;

		if (be.getSpeed() == 0) {
			offset = transported.beltPosition;
			sideOffset = transported.sideOffset;
		}

		if (offset < .5)
			verticalMovement = 0;
		else
			verticalMovement = verticality * (Math.min(offset, be.beltLength - .5f) - .5f);
		Vec3 offsetVec = Vec3.atLowerCornerOf(directionVec)
			.scale(offset);
		if (verticalMovement != 0)
			offsetVec = offsetVec.add(0, verticalMovement, 0);

		boolean onSlope = slope != BeltSlope.HORIZONTAL && Mth.clamp(offset, .5f, be.beltLength - .5f) == offset;
		boolean tiltForward = (slope == BeltSlope.DOWNWARD
			^ beltFacing.getAxisDirection() == AxisDirection.POSITIVE) == (beltFacing.getAxis() == Direction.Axis.Z);
		float slopeAngle = onSlope ? tiltForward ? -45 : 45 : 0;

		Vec3 itemPos = beltStartOffset
			.add(be.getBlockPos()
				.getX(),
				be.getBlockPos()
					.getY(),
				be.getBlockPos()
					.getZ())
			.add(offsetVec);

		if (this.shouldCullItem(itemPos, be.getLevel()))
			return;

		BeltRenderState.Item item = state.addItem();
		item.item.resolve(itemModelResolver, transported.stack, be.getLevel(), ItemDisplayContext.FIXED, 0);
		if (!item.item.present) {
			state.items.remove(state.items.size() - 1);
			return;
		}

		item.offset = offsetVec;
		item.angle = transported.angle;
		item.alongX = beltFacing.getClockWise()
			.getAxis() == Direction.Axis.X;
		item.sideOffset = item.alongX ? sideOffset : -sideOffset;

		if (onContraption) {
			item.light = state.lightCoords;
		} else {
			int segment = (int) Math.floor(offset);
			mutablePos.set(be.getBlockPos())
				.move(directionVec.getX() * segment, verticality * segment, directionVec.getZ() * segment);
			item.light = LevelRenderer.getLightCoords(be.getLevel(), mutablePos);
		}

		item.upright = BeltHelper.isItemUpright(transported.stack);
		item.onSlope = onSlope;
		item.slopeAngle = slopeAngle;
		item.slopeAlongX = slopeAlongX;
		item.isPackage = PackageItem.isPackage(transported.stack);
		item.randomSeed = transported.angle;

		// Stacked copies are only worth drawing close up, or in a Ponder scene where the camera is fixed.
		item.stackCount = 0;
		if (be.getLevel() instanceof PonderLevel
			|| mc.player != null && mc.player.getEyePosition(1.0F)
				.distanceTo(itemPos) < 16)
			item.stackCount = (int) (Mth.log2((int) (transported.stack.getCount()))) / 2;

		if (item.upright) {
			Vec3 vectorForOffset = BeltHelper.getVectorForOffset(be, offset);
			Vec3 diff = vectorForOffset.subtract(cameraPosition);
			item.uprightYRot = (float) (Mth.atan2(diff.x, diff.z) + Math.PI);
		}
	}

	@Override
	protected void submitSafe(BeltRenderState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {

		if (state.drawBelt)
			submitBelt(state, ms, collector);
		if (state.drawItems)
			submitItems(state, ms, collector);
	}

	private void submitBelt(BeltRenderState state, PoseStack ms, SubmitNodeCollector collector) {
		PoseStack localTransforms = new PoseStack();
		TransformStack.of(localTransforms)
			.center()
			.rotateYDegrees(state.yRot)
			.rotateZDegrees(state.zRot)
			.rotateXDegrees(state.xRot)
			.uncenter();

		for (BeltRenderState.Layer layer : state.layers) {
			// A fresh buffer per layer: drawing one consumes its transforms.
			SuperByteBuffer beltBuffer = CachedBuffers.partial(layer.partial, state.blockState)
				.light(state.lightCoords);
			if (layer.scrolling)
				beltBuffer.shiftUVScrolling(layer.spriteShift, layer.scroll);
			beltBuffer.transform(localTransforms);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), beltBuffer);
		}

		if (!state.drawPulley)
			return;

		Direction dir = state.pulleyDirection;
		Supplier<PoseStack> matrixStackSupplier = () -> {
			PoseStack stack = new PoseStack();
			var stacker = TransformStack.of(stack);
			stacker.center();
			if (dir.getAxis() == Direction.Axis.X)
				stacker.rotateYDegrees(90);
			if (dir.getAxis() == Direction.Axis.Y)
				stacker.rotateXDegrees(90);
			stacker.rotateXDegrees(90);
			stacker.uncenter();
			return stack;
		};

		SuperByteBuffer superBuffer =
			CachedBuffers.partialDirectional(AllPartialModels.BELT_PULLEY, state.blockState, dir, matrixStackSupplier);
		KineticBlockEntityRenderer.kineticRotationTransform(superBuffer, state.pulleyAxis, state.pulleyAngle,
			state.pulleyColor, state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superBuffer);
	}

	private void submitItems(BeltRenderState state, PoseStack ms, SubmitNodeCollector collector) {
		ms.pushPose();
		ms.translate(state.beltStartOffset.x, state.beltStartOffset.y, state.beltStartOffset.z);

		for (BeltRenderState.Item item : state.items)
			submitItem(state, item, ms, collector);

		ms.popPose();
	}

	private void submitItem(BeltRenderState state, BeltRenderState.Item item, PoseStack ms,
		SubmitNodeCollector collector) {

		boolean blockItem = item.item.blockItem;
		Random r = new Random(item.randomSeed);

		ms.pushPose();
		TransformStack.of(ms)
			.nudge(item.angle);
		ms.translate(item.offset.x, item.offset.y, item.offset.z);
		ms.translate(item.alongX ? item.sideOffset : 0, 0, item.alongX ? 0 : item.sideOffset);

		boolean slopeShadowOnly = item.upright && item.onSlope;
		float slopeOffset = 1 / 8f;
		if (slopeShadowOnly)
			ms.pushPose();
		if (!item.upright || slopeShadowOnly)
			ms.mulPose((item.slopeAlongX ? Axis.ZP : Axis.XP).rotationDegrees(item.slopeAngle));
		if (item.onSlope)
			ms.translate(0, slopeOffset, 0);

		ms.pushPose();
		ms.translate(0, -1 / 8f + 0.005f, 0);
		ShadowRenderHelper.submitShadow(ms, collector, .75f, .2f);
		ms.popPose();

		if (slopeShadowOnly) {
			ms.popPose();
			ms.translate(0, slopeOffset, 0);
		}

		if (item.upright) {
			ms.mulPose(Axis.YP.rotation(item.uprightYRot));
			ms.translate(0, 3 / 32d, 1 / 16f);
		}

		for (int i = 0; i <= item.stackCount; i++) {
			ms.pushPose();

			boolean box = item.isPackage;
			ms.mulPose(Axis.YP.rotationDegrees(item.angle));
			if (!blockItem && !item.upright) {
				ms.translate(0, -.09375, 0);
				ms.mulPose(Axis.XP.rotationDegrees(90));
			}

			if (blockItem && !box)
				ms.translate(r.nextFloat() * .0625f * i, 0, r.nextFloat() * .0625f * i);

			if (box) {
				ms.translate(0, 4 / 16f, 0);
				ms.scale(1.5f, 1.5f, 1.5f);
			} else {
				ms.scale(.5f, .5f, .5f);
			}

			item.item.submit(ms, collector, item.light);
			ms.popPose();

			if (!item.upright) {
				if (!blockItem)
					ms.mulPose(Axis.YP.rotationDegrees(10));
				ms.translate(0, blockItem ? 1 / 64d : 1 / 16d, 0);
			} else
				ms.translate(0, 0, -1 / 16f);
		}

		ms.popPose();
	}

	public static SpriteShiftEntry getSpriteShiftEntry(DyeColor color, boolean diagonal, boolean bottom) {
		if (color != null) {
			return (diagonal ? AllSpriteShifts.DYED_DIAGONAL_BELTS
				: bottom ? AllSpriteShifts.DYED_OFFSET_BELTS : AllSpriteShifts.DYED_BELTS).get(color);
		} else
			return diagonal ? AllSpriteShifts.BELT_DIAGONAL
				: bottom ? AllSpriteShifts.BELT_OFFSET : AllSpriteShifts.BELT;
	}

	public static PartialModel getBeltPartial(boolean diagonal, boolean start, boolean end, boolean bottom) {
		if (diagonal) {
			if (start)
				return AllPartialModels.BELT_DIAGONAL_START;
			if (end)
				return AllPartialModels.BELT_DIAGONAL_END;
			return AllPartialModels.BELT_DIAGONAL_MIDDLE;
		} else if (bottom) {
			if (start)
				return AllPartialModels.BELT_START_BOTTOM;
			if (end)
				return AllPartialModels.BELT_END_BOTTOM;
			return AllPartialModels.BELT_MIDDLE_BOTTOM;
		} else {
			if (start)
				return AllPartialModels.BELT_START;
			if (end)
				return AllPartialModels.BELT_END;
			return AllPartialModels.BELT_MIDDLE;
		}
	}

}
