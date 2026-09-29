package com.simibubi.create.content.contraptions.actors.contraptionControls;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionControlsMovement.ElevatorFloorSelection;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.utility.DyeHelper;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Couple;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

public class ContraptionControlsRenderer
	extends SmartBlockEntityRenderer<ContraptionControlsBlockEntity, ContraptionControlsRenderer.State> {

	/** How far the button is pressed, and which frame of the indicator ring is showing. */
	public static class State extends com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState {
		public Direction facing = Direction.NORTH;
		public net.minecraft.world.phys.Vec3 buttonMovement = net.minecraft.world.phys.Vec3.ZERO;
		public net.minecraft.world.phys.Vec3 buttonOffset = net.minecraft.world.phys.Vec3.ZERO;
		public int indicatorFrame;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	public ContraptionControlsRenderer(Context context) {
		super(context);
	}

	@Override
	protected void extractSafe(ContraptionControlsBlockEntity be, State state, float partialTicks,
		net.minecraft.world.phys.Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		Direction facing = be.getBlockState()
			.getValue(ContraptionControlsBlock.FACING)
			.getOpposite();
		state.facing = facing;

		Vec3 buttonMovementAxis =
			VecHelper.rotate(new Vec3(0, 1, -.325), AngleHelper.horizontalAngle(facing), Axis.Y);
		state.buttonMovement = buttonMovementAxis.scale(-0.07f + -1 / 24f * be.button.getValue(partialTicks));
		state.buttonOffset = buttonMovementAxis.scale(0.07f);
		state.indicatorFrame = ((((int) be.indicator.getValue(partialTicks) / 45) % 8) + 8) % 8;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector,
		net.minecraft.client.renderer.state.level.CameraRenderState camera) {

		ms.pushPose();
		ms.translate(state.buttonMovement.x, state.buttonMovement.y, state.buttonMovement.z);
		super.submitSafe(state, ms, collector, camera);
		ms.translate(state.buttonOffset.x, state.buttonOffset.y, state.buttonOffset.z);

		com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
			RenderTypes.solidMovingBlock(),
			CachedBuffers.partialFacing(AllPartialModels.CONTRAPTION_CONTROLS_BUTTON, state.blockState, state.facing)
				.light(state.lightCoords));
		ms.popPose();

		com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
			RenderTypes.solidMovingBlock(),
			CachedBuffers.partialFacing(AllPartialModels.CONTRAPTION_CONTROLS_INDICATOR.get(state.indicatorFrame),
				state.blockState, state.facing)
				.light(state.lightCoords));
	}

	/**
	 * The contraption actor entry point - this block's own state (button/indicator) has been on the
	 * modern contract since Round 47; this is the elevator floor display, which was the round's
	 * documented font-runtime blocker. Migrated once {@link NixieTubeRenderer#submitInWorldString}
	 * proved {@code SubmitNodeCollector.submitText} sufficient for the same "coloured 3D text, full
	 * bright" problem this text has always used ({@code drawInWorldString} hardcoded
	 * {@code LightCoordsUtil.FULL_BRIGHT} too, before this round touched it - not a new choice).
	 *
	 * <p>{@code frame} already arrives translated to this actor's block position
	 * ({@code ContraptionEntityRenderer} calls {@code frame.at(actorPos)} before this runs) - the old
	 * code's {@code translate(ctx.localPos)} is gone because of that, not lost.
	 */
	public static class ActorState extends ActorRenderState {
		float buttonDepth;

		boolean showText;
		String text = "";
		int textColor;
		int textShadowColor;

		boolean showDescription;
		String description = "";
		int descriptionColor;
	}

	@Nullable
	public static ActorState extractInContraption(MovementContext ctx, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		if (!(ctx.temporaryData instanceof ElevatorFloorSelection efs))
			return null;
		if (!AllBlocks.CONTRAPTION_CONTROLS.has(ctx.state))
			return null;

		ActorState state = new ActorState();
		state.frame = frame;
		state.blockState = ctx.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, ctx.localPos);

		Entity cameraEntity = Minecraft.getInstance()
			.getCameraEntity();
		float playerDistance = (float) (ctx.position == null || cameraEntity == null ? 0
			: ctx.position.distanceToSqr(cameraEntity.getEyePosition()));

		float flicker = renderWorld.getRandom()
			.nextFloat();
		Couple<Integer> couple = DyeHelper.getDyeColors(efs.targetYEqualsSelection ? DyeColor.WHITE : DyeColor.ORANGE);
		int brightColor = couple.getFirst();
		int darkColor = couple.getSecond();
		int flickeringBrightColor = Color.mixColors(brightColor, darkColor, flicker / 4);

		if (ctx.contraption.getBlockEntityClientSide(ctx.localPos) instanceof ContraptionControlsBlockEntity cbe)
			state.buttonDepth = -1 / 24f * cbe.button.getValue(AnimationTickHolder.getPartialTicks());

		state.text = efs.currentShortName;
		state.showText = !state.text.isBlank() && playerDistance < 100;
		state.textColor = flickeringBrightColor;
		state.textShadowColor = Color.mixColors(darkColor, 0, .35f);

		state.description = efs.currentLongName;
		state.showDescription = !state.description.isBlank() && playerDistance < 20;
		state.descriptionColor = flickeringBrightColor;

		return state;
	}

	public static void submitInContraption(ActorState state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector) {
		Direction facing = state.blockState.getValue(ContraptionControlsBlock.FACING)
			.getOpposite();

		ms.pushPose();
		ms.translate(0, state.buttonDepth, 0);
		SuperByteBuffer buffer = CachedBuffers.deferredPartial(AllPartialModels.CONTRAPTION_CONTROLS_BUTTON, state.blockState)
			.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing)), Direction.UP)
			.light(state.lightCoords)
			.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), buffer);
		ms.popPose();

		if (!state.showText && !state.showDescription)
			return;

		ms.pushPose();
		var msr = TransformStack.of(ms);
		msr.rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing)), Direction.UP);
		ms.translate(0.275f + 0.125f, 1 + 2 / 16f, 0.5f);
		msr.rotate(AngleHelper.rad(67.5f), Direction.WEST);

		if (state.showText) {
			int actualWidth = Minecraft.getInstance().font.width(state.text);
			int width = Math.max(actualWidth, 12);
			float scale = 1 / (5f * (width - .5f));
			float heightCentering = (width - 8f) / 2;

			ms.pushPose();
			ms.translate(0, .15f, state.buttonDepth - .25f);
			ms.scale(scale, -scale, scale);
			ms.translate((float) Math.max(0, width - actualWidth) / 2, heightCentering, 0);
			NixieTubeRenderer.submitInWorldString(ms, collector, state.text, state.textColor);
			ms.translate(.5f, .5f, -1 / 16f);
			NixieTubeRenderer.submitInWorldString(ms, collector, state.text, state.textShadowColor);
			ms.popPose();
		}

		if (state.showDescription) {
			int actualWidth = Minecraft.getInstance().font.width(state.description);
			int width = Math.max(actualWidth, 55);
			float scale = 1 / (3f * (width - .5f));
			float heightCentering = (width - 8f) / 2;

			ms.pushPose();
			ms.translate(-.0635f, 0.06f, state.buttonDepth - .25f);
			ms.scale(scale, -scale, scale);
			ms.translate((float) Math.max(0, width - actualWidth) / 2, heightCentering, 0);
			NixieTubeRenderer.submitInWorldString(ms, collector, state.description, state.descriptionColor);
			ms.popPose();
		}

		ms.popPose();
	}
}
