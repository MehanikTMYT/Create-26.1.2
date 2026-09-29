package com.simibubi.create.content.kinetics.mechanicalArm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ArmRenderer extends KineticBlockEntityRenderer<ArmBlockEntity, ArmRenderer.State> {

	/**
	 * The arm's four joint angles, its tint, and whatever it is holding.
	 *
	 * The angles are interpolated from the block entity, and while the arm is dancing they come from the
	 * world clock instead - either way they cannot be worked out during submission.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public boolean usingFlywheel;
		public boolean inverted;
		public boolean goggles;
		public int color = 0xFFFFFF;
		public float baseAngle;
		public float lowerArmAngle;
		public float upperArmAngle;
		public float headAngle;

		public final RenderedItem heldItem = new RenderedItem();
		public boolean isBlockItem;
	}

	private final ItemModelResolver itemModelResolver;

	public ArmRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * The arm reaches several blocks out from its own, and what it carries goes with it.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(ArmBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.heldItem.clear();
		ItemStack item = be.heldItem;
		boolean hasItem = !item.isEmpty();
		state.usingFlywheel = VisualizationManager.supportsVisualization(be.getLevel());

		if (state.usingFlywheel && !hasItem)
			return;

		if (hasItem) {
			state.heldItem.resolve(itemModelResolver, item, be.getLevel(), ItemDisplayContext.FIXED, 0);
			state.isBlockItem = item.getItem() instanceof BlockItem && state.heldItem.blockItem;
		}

		BlockState blockState = be.getBlockState();
		state.inverted = blockState.getValue(ArmBlock.CEILING);
		state.goggles = be.goggles;

		boolean rave = be.phase == Phase.DANCING && be.getSpeed() != 0;
		if (rave) {
			float renderTick = AnimationTime.getRenderTime(be.getLevel()) + (be.hashCode() % 64);
			state.baseAngle = (renderTick * 10) % 360;
			state.lowerArmAngle = Mth.lerp((Mth.sin(renderTick / 4) + 1) / 2, -45, 15);
			state.upperArmAngle = Mth.lerp((Mth.sin(renderTick / 8) + 1) / 4, -45, 95);
			state.headAngle = -state.lowerArmAngle;
			state.color = Color.rainbowColor(AnimationTickHolder.getTicks() * 100)
				.getRGB();
		} else {
			state.baseAngle = be.baseAngle.getValue(partialTicks);
			state.lowerArmAngle = be.lowerArmAngle.getValue(partialTicks) - 135;
			state.upperArmAngle = be.upperArmAngle.getValue(partialTicks) - 90;
			state.headAngle = be.headAngle.getValue(partialTicks);
			state.color = 0xFFFFFF;
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		boolean hasItem = state.heldItem.present;
		if (state.usingFlywheel && !hasItem)
			return;

		RenderType renderType = state.goggles ? RenderTypes.cutoutMovingBlock() : RenderTypes.solidMovingBlock();

		PoseStack msLocal = new PoseStack();
		var msr = TransformStack.of(msLocal);

		msr.center();
		if (state.inverted)
			msr.rotateXDegrees(180);

		if (state.usingFlywheel)
			doItemTransforms(msr, state.baseAngle, state.lowerArmAngle, state.upperArmAngle, state.headAngle);
		else
			submitArm(state, ms, msLocal, msr, collector, renderType, hasItem);

		if (!hasItem)
			return;

		ms.pushPose();
		float itemScale = state.isBlockItem ? .5f : .625f;
		msr.rotateXDegrees(90);
		msLocal.translate(0, state.isBlockItem ? -9 / 16f : -10 / 16f, 0);
		msLocal.scale(itemScale, itemScale, itemScale);
		ms.last()
			.pose()
			.mul(msLocal.last()
				.pose());
		state.heldItem.submit(ms, collector, state.lightCoords);
		ms.popPose();
	}

	private void submitArm(State state, PoseStack ms, PoseStack msLocal, TransformStack msr,
		SubmitNodeCollector collector, RenderType renderType, boolean hasItem) {

		BlockState blockState = state.blockState;
		int light = state.lightCoords;
		boolean invertedClaw = state.inverted && state.goggles;

		transformBase(msr, state.baseAngle);
		submitPart(collector, ms, renderType, CachedBuffers.partial(AllPartialModels.ARM_BASE, blockState)
			.light(light), msLocal);

		transformLowerArm(msr, state.lowerArmAngle);
		submitPart(collector, ms, renderType, CachedBuffers.partial(AllPartialModels.ARM_LOWER_BODY, blockState)
			.light(light)
			.color(state.color), msLocal);

		transformUpperArm(msr, state.upperArmAngle);
		submitPart(collector, ms, renderType, CachedBuffers.partial(AllPartialModels.ARM_UPPER_BODY, blockState)
			.light(light)
			.color(state.color), msLocal);

		transformHead(msr, state.headAngle);
		if (invertedClaw)
			msr.rotateZDegrees(180);
		submitPart(collector, ms, renderType, CachedBuffers
			.partial(state.goggles ? AllPartialModels.ARM_CLAW_BASE_GOGGLES : AllPartialModels.ARM_CLAW_BASE,
				blockState)
			.light(light), msLocal);
		if (invertedClaw)
			msr.rotateZDegrees(180);

		for (int flip : Iterate.positiveAndNegative) {
			msLocal.pushPose();
			transformClawHalf(msr, hasItem, state.isBlockItem, flip);
			// A fresh grip buffer per half: drawing one consumes its transforms.
			submitPart(collector, ms, renderType, CachedBuffers
				.partial(flip > 0 ? AllPartialModels.ARM_CLAW_GRIP_LOWER : AllPartialModels.ARM_CLAW_GRIP_UPPER,
					blockState)
				.light(light), msLocal);
			msLocal.popPose();
		}
	}

	private static void submitPart(SubmitNodeCollector collector, PoseStack ms, RenderType renderType,
		SuperByteBuffer buffer, PoseStack msLocal) {
		buffer.transform(msLocal);
		SuperBufferSubmit.submit(collector, ms, renderType, buffer);
	}

	private void doItemTransforms(TransformStack msr, float baseAngle, float lowerArmAngle, float upperArmAngle,
		float headAngle) {
		transformBase(msr, baseAngle);
		transformLowerArm(msr, lowerArmAngle);
		transformUpperArm(msr, upperArmAngle);
		transformHead(msr, headAngle);
	}

	public static void transformClawHalf(TransformStack msr, boolean hasItem, boolean isBlockItem, int flip) {
		msr.translate(0, -flip * (hasItem ? isBlockItem ? 3 / 16f : 5 / 64f : 1 / 16f), -6 / 16d);
	}

	public static void transformHead(TransformStack msr, float headAngle) {
		msr.translate(0, 0, -15 / 16d);
		msr.rotateXDegrees(headAngle - 45f);
	}

	public static void transformUpperArm(TransformStack msr, float upperArmAngle) {
		msr.translate(0, 0, -14 / 16d);
		msr.rotateXDegrees(upperArmAngle - 90);
	}

	public static void transformLowerArm(TransformStack msr, float lowerArmAngle) {
		msr.translate(0, 2 / 16d, 0);
		msr.rotateXDegrees(lowerArmAngle + 135);
	}

	public static void transformBase(TransformStack msr, float baseAngle) {
		msr.translate(0, 4 / 16d, 0);
		msr.rotateYDegrees(baseAngle);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(State state) {
		return CachedBuffers.partial(AllPartialModels.ARM_COG, state.renderedBlockState);
	}

}
