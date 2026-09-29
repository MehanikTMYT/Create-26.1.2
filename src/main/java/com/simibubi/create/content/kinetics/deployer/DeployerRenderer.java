package com.simibubi.create.content.kinetics.deployer;

import java.util.List;

import static com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE;
import static com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity.Mode;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import com.simibubi.create.foundation.animation.AnimationTime;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.catnip.api.nbt.NBTHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.simibubi.create.foundation.utility.CreateNbt;

public class DeployerRenderer extends SafeBlockEntityRenderer<DeployerBlockEntity, DeployerRenderer.State> {

	/**
	 * The pole, the hand, the shaft behind them and whatever the deployer is holding.
	 *
	 * A deployer is not a smart renderer but does show a filter, so it owns the slot pool. It carries the
	 * kinetic rotation too, because the shaft it drives turns with the network.
	 */
	public static class State extends com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState {
		public final com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxes valueBoxes =
			new com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxes();

		public final com.simibubi.create.foundation.blockEntity.renderer.RenderedItem heldItem =
			new com.simibubi.create.foundation.blockEntity.renderer.RenderedItem();
		public Vec3 handOffset = Vec3.ZERO;
		public boolean punching;
		public boolean displayMode;
		public boolean isBlockItem;
		public float itemYRot;
		public float itemXRot;
		public float displaySpin;

		public boolean drawComponents;
		public BlockState shaftState;
		public PartialModel handPose;
	}

	private final net.minecraft.client.renderer.item.ItemModelResolver itemModelResolver;

	public DeployerRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(DeployerBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.valueBoxes.clear();
		state.heldItem.clear();

		extractItem(be, state, partialTicks);
		FilteringRenderer.extractOnBlockEntity(be, state.valueBoxes, itemModelResolver);

		state.drawComponents = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.drawComponents)
			return;

		state.handOffset = getHandOffset(be, partialTicks, be.getBlockState());
		state.handPose = be.getHandPose();
		state.shaftState = getRenderedBlockState(be);
		state.rotationAxis = KineticBlockEntityRenderer.getRotationAxisOf(be);
		state.angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), state.rotationAxis);
		state.color = KineticBlockEntityRenderer.getKineticColor(be);
	}

	private void extractItem(DeployerBlockEntity be, State state, float partialTicks) {
		if (be.heldItem.isEmpty())
			return;

		BlockState deployerState = be.getBlockState();
		state.handOffset = getHandOffset(be, partialTicks, deployerState);

		Direction facing = deployerState.getValue(FACING);
		boolean punching = be.mode == Mode.PUNCH;
		state.punching = punching;
		state.itemYRot = AngleHelper.horizontalAngle(facing) + 180;
		state.itemXRot = facing == Direction.UP ? 90 : facing == Direction.DOWN ? 270 : 0;
		state.displayMode = facing == Direction.UP && be.getSpeed() == 0 && !punching;

		ItemDisplayContext transform =
			state.displayMode ? ItemDisplayContext.GROUND
				: punching ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.FIXED;
		state.heldItem.resolve(itemModelResolver, be.heldItem, be.getLevel(), transform, 0);
		state.isBlockItem = be.heldItem.getItem() instanceof BlockItem && state.heldItem.blockItem;

		if (state.displayMode)
			state.displaySpin = AnimationTime.getRenderTime(be.getLevel());
	}

	@Override
	protected void submitSafe(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector,
		net.minecraft.client.renderer.state.level.CameraRenderState camera) {

		submitItem(state, ms, collector);

		for (com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderState box : state.valueBoxes.active())
			com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxRenderer.submitValueBox(box, ms, collector,
				state.lightCoords);

		if (!state.drawComponents)
			return;

		SuperByteBuffer shaft = CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK, state.shaftState);
		KineticBlockEntityRenderer.kineticRotationTransform(shaft, state.rotationAxis, state.angle, state.color,
			state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), shaft);

		Vec3 offset = state.handOffset;
		SuperByteBuffer pole = CachedBuffers.partial(AllPartialModels.DEPLOYER_POLE, state.blockState);
		SuperByteBuffer hand = CachedBuffers.partial(state.handPose, state.blockState);

		transform(pole.translate(offset.x, offset.y, offset.z), state.blockState, true).light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), pole);

		transform(hand.translate(offset.x, offset.y, offset.z), state.blockState, false).light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), hand);
	}

	private static void submitItem(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector) {
		if (!state.heldItem.present)
			return;

		Vec3 offset = state.handOffset.add(VecHelper.getCenterOf(BlockPos.ZERO));
		ms.pushPose();
		ms.translate(offset.x, offset.y, offset.z);
		ms.mulPose(Axis.YP.rotationDegrees(state.itemYRot));

		if (!state.displayMode) {
			ms.mulPose(Axis.XP.rotationDegrees(state.itemXRot));
			ms.translate(0, 0, -11 / 16f);
		}
		if (state.punching)
			ms.translate(0, 1 / 8f, -1 / 16f);

		if (state.displayMode) {
			float scale = state.isBlockItem ? 1.25f : 1;
			ms.translate(0, state.isBlockItem ? 9 / 16f : 11 / 16f, 0);
			ms.scale(scale, scale, scale);
			ms.mulPose(Axis.YP.rotationDegrees(state.displaySpin));
		} else {
			float scale = state.punching ? .75f : state.isBlockItem ? .75f - 1 / 64f : .5f;
			ms.scale(scale, scale, scale);
		}

		state.heldItem.submit(ms, collector, state.lightCoords);
		ms.popPose();
	}

	protected Vec3 getHandOffset(DeployerBlockEntity be, float partialTicks, BlockState blockState) {
		float distance = be.getHandOffset(partialTicks);
		return Vec3.atLowerCornerOf(blockState.getValue(FACING).getUnitVec3i()).scale(distance);
	}

	protected BlockState getRenderedBlockState(KineticBlockEntity be) {
		return KineticBlockEntityRenderer.shaft(KineticBlockEntityRenderer.getRotationAxisOf(be));
	}

	private static SuperByteBuffer transform(SuperByteBuffer buffer, BlockState deployerState, boolean axisDirectionMatters) {
		Direction facing = deployerState.getValue(FACING);
		float yRot = AngleHelper.horizontalAngle(facing);
		float xRot = facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
		float zRot =
			axisDirectionMatters && (deployerState.getValue(AXIS_ALONG_FIRST_COORDINATE) ^ facing.getAxis() == Direction.Axis.Z) ? 90
				: 0;

		buffer.rotateCentered((float) ((yRot) / 180 * Math.PI), Direction.UP);
		buffer.rotateCentered((float) ((xRot) / 180 * Math.PI), Direction.EAST);
		buffer.rotateCentered((float) ((zRot) / 180 * Math.PI), Direction.SOUTH);
		return buffer;
	}

	/**
	 * The deployer as it is mounted on a contraption.
	 *
	 * <p>This one reads the most gameplay state of the three representatives, and almost none of it
	 * survives as an object. The pole's extension is a distance computed from the actor's live
	 * position and motion against the centre of the block it is passing through - two mutable vectors
	 * and an interpolation - so the extension is resolved to a single number here. The hand pose comes
	 * from the block entity's serialised NBT, which the contraption owns and rewrites.
	 *
	 * <p>The shaft's spin is left as a speed rather than an angle for the same reason the drill's is:
	 * the clock is read at draw time, the speed is not.
	 */
	public static DeployerActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		DeployerActorState state = new DeployerActorState();
		BlockState blockState = context.state;
		state.frame = frame;
		state.blockState = blockState;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.handPose = getHandPose(CreateNbt.readEnum(context.blockEntityData, "Mode", Mode.class));
		state.disabled = context.disabled;
		state.speed = context.contraption.stalled ? 0 : (float) context.getAnimationSpeed();

		state.rotationAxis = blockState.getBlock() instanceof IRotate def ? def.getRotationAxis(blockState)
			: Direction.Axis.Y;

		double factor;
		if (context.contraption.stalled || context.position == null || context.data.contains("StationaryTimer")) {
			factor = Mth.sin(AnimationTickHolder.getRenderTime() * .5f) * .25f + .25f;
		} else {
			Vec3 center = VecHelper.getCenterOf(BlockPos.containing(context.position));
			double distance = context.position.distanceTo(center);
			double nextDistance = context.position.add(context.motion)
				.distanceTo(center);
			factor = .5f - Mth.clamp(Mth.lerp(AnimationTickHolder.getPartialTicks(), distance, nextDistance), 0, 1);
		}
		state.extension = Vec3.atLowerCornerOf(blockState.getValue(FACING)
			.getUnitVec3i())
			.scale(factor);

		return state;
	}

	public static void submitInContraption(DeployerActorState state, PoseStack ms, SubmitNodeCollector collector) {
		float angle = (AnimationTickHolder.getRenderTime() / 20 * state.speed) % 360;

		// A fresh stack carrying the frame. The old code pushed and popped on the contraption's shared
		// model stack; there is no shared stack any more, so nothing can be left dirty for the next
		// actor.
		PoseStack local = state.frame.toPoseStack();

		SuperByteBuffer shaft = CachedBuffers.deferredBlock(AllBlocks.SHAFT.getDefaultState());
		SuperByteBuffer pole = CachedBuffers.deferredPartial(AllPartialModels.DEPLOYER_POLE, state.blockState);
		SuperByteBuffer hand = CachedBuffers.deferredPartial(state.handPose, state.blockState);

		local.pushPose();
		TransformStack.of(local)
			.center()
			.rotateYDegrees(state.rotationAxis == Direction.Axis.Z ? 90 : 0)
			.rotateZDegrees(state.rotationAxis.isHorizontal() ? 90 : 0)
			.uncenter();
		shaft.transform(local);
		shaft.rotateCentered(angle, Direction.get(AxisDirection.POSITIVE, Direction.Axis.Y));
		local.popPose();

		if (!state.disabled)
			local.translate(state.extension.x, state.extension.y, state.extension.z);
		pole.transform(local);
		hand.transform(local);

		transform(pole, state.blockState, true);
		transform(hand, state.blockState, false);

		// Three separate buffers, three separate submissions: renderInto resets a SuperByteBuffer's
		// mutable state, so a buffer may not be shared between deferred draws.
		for (SuperByteBuffer piece : List.of(shaft, pole, hand)) {
			piece.light(state.lightCoords)
				.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), piece);
		}
	}

	/** @see #extractInContraption */
	public static class DeployerActorState extends ActorRenderState {
		public PartialModel handPose = AllPartialModels.DEPLOYER_HAND_POINTING;
		public Direction.Axis rotationAxis = Direction.Axis.Y;
		public Vec3 extension = Vec3.ZERO;
		public float speed;
		public boolean disabled;
	}

	static PartialModel getHandPose(DeployerBlockEntity.Mode mode) {
		return mode == DeployerBlockEntity.Mode.PUNCH ? AllPartialModels.DEPLOYER_HAND_PUNCHING : AllPartialModels.DEPLOYER_HAND_POINTING;
	}

}
