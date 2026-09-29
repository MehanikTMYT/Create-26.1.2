package com.simibubi.create.content.kinetics.saw;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderState;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SawRenderer extends SafeBlockEntityRenderer<SawBlockEntity, SawRendererState> {

	private final ItemModelResolver itemModelResolver;

	public SawRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public SawRendererState createRenderState() {
		return new SawRendererState();
	}

	@Override
	protected void extractSafe(SawBlockEntity be, SawRendererState state, float partialTicks, Vec3 cameraPosition) {
		state.valueBoxes.clear();
		state.items.clear();

		extractBlade(be, state);
		extractItems(be, state, partialTicks);
		FilteringRenderer.extractOnBlockEntity(be, state.valueBoxes, itemModelResolver);

		state.drawShaft = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.drawShaft)
			return;

		BlockState blockState = be.getBlockState();
		state.shaftIsHalf = blockState.getValue(FACING)
			.getAxis()
			.isHorizontal();
		state.shaftState = state.shaftIsHalf
			? blockState.rotate(be.getLevel(), be.getBlockPos(), Rotation.CLOCKWISE_180)
			: getRenderedBlockState(be);

		state.rotationAxis = KineticBlockEntityRenderer.getRotationAxisOf(be);
		state.angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), state.rotationAxis);
		state.color = KineticBlockEntityRenderer.getKineticColor(be);
	}

	private static void extractBlade(SawBlockEntity be, SawRendererState state) {
		BlockState blockState = be.getBlockState();
		PartialModel partial;
		float speed = be.getSpeed();
		boolean rotate = false;

		if (SawBlock.isHorizontal(blockState)) {
			if (speed > 0) {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_ACTIVE;
			} else if (speed < 0) {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_REVERSED;
			} else {
				partial = AllPartialModels.SAW_BLADE_HORIZONTAL_INACTIVE;
			}
		} else {
			if (speed > 0) {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_ACTIVE;
			} else if (speed < 0) {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_REVERSED;
			} else {
				partial = AllPartialModels.SAW_BLADE_VERTICAL_INACTIVE;
			}
			if (blockState.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE))
				rotate = true;
		}

		state.blade = partial;
		state.rotateBlade = rotate;
	}

	private void extractItems(SawBlockEntity be, SawRendererState state, float partialTicks) {
		state.drawItems = false;

		if (be.getBlockState()
			.getValue(SawBlock.FACING) != Direction.UP)
			return;
		if (be.inventory.isEmpty())
			return;

		boolean alongZ = !be.getBlockState()
			.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE);
		float duration = be.inventory.recipeDuration;
		boolean moving = duration != 0;
		float offset = moving ? (float) (be.inventory.remainingTime) / duration : 0;
		float processingSpeed = Mth.clamp(Math.abs(be.getSpeed()) / 32, 1, 128);

		if (moving) {
			offset = Mth.clamp(offset + ((-partialTicks + .5f) * processingSpeed) / duration, 0.125f, 1f);
			if (!be.inventory.appliedRecipe)
				offset += 1;
			offset /= 2;
		}
		if (be.getSpeed() == 0)
			offset = .5f;
		if (be.getSpeed() < 0 ^ alongZ)
			offset = 1 - offset;

		int outputs = 0;
		for (int i = 1; i < be.inventory.getSlots(); i++)
			if (!be.inventory.getStackInSlot(i)
				.isEmpty())
				outputs++;

		state.drawItems = true;
		state.alongZ = alongZ;
		state.itemOffset = offset;
		state.outputs = outputs;

		int renderedIndex = 0;
		for (int i = 0; i < be.inventory.getSlots(); i++) {
			ItemStack stack = be.inventory.getStackInSlot(i);
			if (stack.isEmpty())
				continue;

			SawRendererState.TableItem tableItem = new SawRendererState.TableItem();
			tableItem.item.resolve(itemModelResolver, stack, be.getLevel(), ItemDisplayContext.FIXED, 0);
			if (!tableItem.item.present)
				continue;

			tableItem.slot = i;
			tableItem.renderedIndex = renderedIndex;
			tableItem.isPackage = PackageItem.isPackage(stack);
			state.items.add(tableItem);
			renderedIndex++;
		}
	}

	@Override
	protected void submitSafe(SawRendererState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {

		submitBlade(state, ms, collector);
		submitItems(state, ms, collector);

		for (ValueBoxRenderState box : state.valueBoxes.active())
			ValueBoxRenderer.submitValueBox(box, ms, collector, state.lightCoords);

		if (!state.drawShaft)
			return;

		SuperByteBuffer shaft = state.shaftIsHalf
			? CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state.shaftState)
			: CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK, state.shaftState);
		KineticBlockEntityRenderer.kineticRotationTransform(shaft, state.rotationAxis, state.angle, state.color,
			state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), shaft);
	}

	private static void submitBlade(SawRendererState state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer superBuffer = CachedBuffers.partialFacing(state.blade, state.blockState);
		if (state.rotateBlade)
			superBuffer.rotateCentered(AngleHelper.rad(90), Direction.UP);
		superBuffer.color(0xFFFFFF)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), superBuffer);
	}

	private static void submitItems(SawRendererState state, PoseStack ms, SubmitNodeCollector collector) {
		if (!state.drawItems)
			return;

		ms.pushPose();
		if (state.alongZ)
			ms.mulPose(Axis.YP.rotationDegrees(90));
		ms.translate(state.outputs <= 1 ? .5 : .25, 0, state.itemOffset);
		ms.translate(state.alongZ ? -1 : 0, 0, 0);

		for (SawRendererState.TableItem tableItem : state.items) {
			boolean blockItem = tableItem.item.blockItem;
			ms.pushPose();
			ms.translate(0, blockItem ? .925f : 13f / 16f, 0);

			if (tableItem.slot > 0 && state.outputs > 1) {
				ms.translate((0.5 / (state.outputs - 1)) * tableItem.renderedIndex, 0, 0);
				TransformStack.of(ms)
					.nudge(tableItem.slot * 133);
			}

			if (tableItem.isPackage) {
				ms.translate(0, 4 / 16f, 0);
				ms.scale(1.5f, 1.5f, 1.5f);
			} else {
				ms.scale(.5f, .5f, .5f);
				ms.mulPose(Axis.XP.rotationDegrees(90));
			}

			tableItem.item.submit(ms, collector, state.lightCoords);
			ms.popPose();
		}

		ms.popPose();
	}

	protected BlockState getRenderedBlockState(KineticBlockEntity be) {
		return KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(be));
	}

	/** The contraption pipeline, which still draws immediately with a buffer source of its own. */
	/**
	 * The saw blade as it is mounted on a contraption.
	 *
	 * <p>Which blade model is used is decided here rather than in submission, because the decision
	 * reads three pieces of gameplay state that can all change within a tick: whether the contraption
	 * has stalled, whether the saw is moving backwards relative to its own facing, and its animation
	 * speed. {@code context.rotation} in particular is a live operator owned by the contraption.
	 *
	 * <p>The block-entity path picks the same four models from the same two questions; what differs is
	 * that a mounted saw also asks which way its facing has been rotated <em>by the contraption</em>,
	 * which a stationary saw has no equivalent of.
	 */
	public static SawActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		SawActorState state = new SawActorState();
		BlockState blockState = context.state;
		state.frame = frame;
		state.blockState = blockState;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.facing = blockState.getValue(SawBlock.FACING);

		Vec3 facingVec = context.rotation.apply(Vec3.atLowerCornerOf(state.facing.getUnitVec3i()));
		boolean horizontal = Direction.getApproximateNearest(facingVec.x, facingVec.y, facingVec.z)
			.getAxis()
			.isHorizontal();
		boolean backwards = VecHelper.isVecPointingTowards(context.relativeMotion, state.facing.getOpposite());
		boolean moving = context.getAnimationSpeed() != 0;
		boolean animate = (context.contraption.stalled && horizontal)
			|| (!context.contraption.stalled && !backwards && moving);

		if (SawBlock.isHorizontal(blockState))
			state.blade = animate ? AllPartialModels.SAW_BLADE_HORIZONTAL_ACTIVE
				: AllPartialModels.SAW_BLADE_HORIZONTAL_INACTIVE;
		else
			state.blade = animate ? AllPartialModels.SAW_BLADE_VERTICAL_ACTIVE
				: AllPartialModels.SAW_BLADE_VERTICAL_INACTIVE;

		state.horizontal = SawBlock.isHorizontal(blockState);
		state.alongFirstCoordinate = !state.horizontal && blockState.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE);
		return state;
	}

	public static void submitInContraption(SawActorState state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer superBuffer = CachedBuffers.deferredPartial(state.blade, state.blockState);
		superBuffer.transform(state.frame.model())
			.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(state.facing))
			.rotateXDegrees(AngleHelper.verticalAngle(state.facing));

		if (!state.horizontal)
			superBuffer.rotateZDegrees(state.alongFirstCoordinate ? 90 : 0);

		superBuffer.uncenter()
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());

		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), superBuffer);
	}

	/** @see #extractInContraption */
	public static class SawActorState extends ActorRenderState {
		public Direction facing = Direction.NORTH;
		public PartialModel blade = AllPartialModels.SAW_BLADE_HORIZONTAL_INACTIVE;
		public boolean horizontal;
		public boolean alongFirstCoordinate;
	}

}
