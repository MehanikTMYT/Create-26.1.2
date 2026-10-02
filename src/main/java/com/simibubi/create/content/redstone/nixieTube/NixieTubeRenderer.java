package com.simibubi.create.content.redstone.nixieTube;

import com.simibubi.create.foundation.gui.LegacyTextColor;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.redstone.nixieTube.DoubleFaceAttachedBlock.DoubleAttachFace;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.RenderTypes;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.utility.DyeHelper;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Couple;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class NixieTubeRenderer extends SafeBlockEntityRenderer<NixieTubeBlockEntity, NixieTubeRenderer.State> {

	static final int GLOW_VIEW_DISTANCE = 100;

	/** Which pass a signal lamp piece belongs in. */
	public enum Pass {
		SOLID, TRANSLUCENT, ADDITIVE
	}

	/**
	 * One piece of a signal lamp, with everything about it already decided.
	 *
	 * The signal branch has a lot of conditions - which light is lit, whether it is yellow, which way the
	 * tube is flipped, whether the viewer is close enough for the glow - and every one of them reads the
	 * block entity or the camera. They are all resolved during extraction, so submission just places what
	 * the list says.
	 */
	public record Piece(PartialModel model, Pass pass, float translateX, float scaleX, float scaleY, float scaleZ,
		int light, boolean tinted, int r, int g, int b) {
	}

	public static class State extends CreateBlockEntityRenderState {
		public float yRot;
		public float zRot;
		public boolean signalMode;

		// -- digits --
		public DoubleAttachFace face = DoubleAttachFace.FLOOR;
		public String firstString = "";
		public String secondString = "";
		public float height;
		public int brightColor;
		public int darkColor;
		public float firstFlicker;
		public float secondFlicker;

		// -- signal lamps --
		public boolean flipZ;
		public final List<Piece> pieces = new ArrayList<>();
	}

	public NixieTubeRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(NixieTubeBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.pieces.clear();

		BlockState blockState = be.getBlockState();
		DoubleAttachFace face = blockState.getValue(NixieTubeBlock.FACE);
		state.face = face;
		state.yRot = AngleHelper.horizontalAngle(blockState.getValue(NixieTubeBlock.FACING)) - 90
			+ (face == DoubleAttachFace.WALL_REVERSED ? 180 : 0);
		state.zRot = face == DoubleAttachFace.WALL ? -90 : face == DoubleAttachFace.WALL_REVERSED ? 90 : 0;

		state.signalMode = be.signalState != null || be.computerSignal != null;
		if (state.signalMode) {
			extractSignal(be, state, partialTicks, cameraPosition);
			return;
		}

		state.height = face == DoubleAttachFace.CEILING ? 5 : 3;

		Couple<String> s = be.getDisplayedStrings();
		state.firstString = s.getFirst();
		state.secondString = s.getSecond();

		DyeColor color = NixieTubeBlock.colorOf(blockState);
		Couple<Integer> couple = DyeHelper.getDyeColors(color);
		state.brightColor = couple.getFirst();
		state.darkColor = couple.getSecond();

		// The flicker is drawn from the level's random, which submission cannot reach.
		RandomSource random = be.getLevel()
			.getRandom();
		state.firstFlicker = random.nextFloat();
		state.secondFlicker = random.nextFloat();
	}

	private void extractSignal(NixieTubeBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		BlockState blockState = be.getBlockState();
		Direction facing = NixieTubeBlock.getFacing(blockState);

		state.flipZ = facing == Direction.DOWN;
		boolean invertTubes =
			facing == Direction.DOWN || blockState.getValue(NixieTubeBlock.FACE) == DoubleAttachFace.WALL_REVERSED;

		state.pieces.add(new Piece(AllPartialModels.SIGNAL_PANEL, Pass.SOLID, 0, 1, 1, 1, state.lightCoords, false, 0,
			0, 0));

		float renderTime = AnimationTime.getRenderTime(be.getLevel());
		Vec3 lampVec = Vec3.atCenterOf(be.getBlockPos());
		Vec3 diff = lampVec.subtract(cameraPosition);
		boolean glow = diff.lengthSqr() < GLOW_VIEW_DISTANCE * GLOW_VIEW_DISTANCE;

		if (be.signalState != null) {
			for (boolean first : Iterate.trueAndFalse) {
				if (first && !be.signalState.isRedLight(renderTime))
					continue;
				if (!first && !be.signalState.isGreenLight(renderTime) && !be.signalState.isYellowLight(renderTime))
					continue;

				boolean flip = first == invertTubes;
				boolean yellow = be.signalState.isYellowLight(renderTime);
				float tx = flip ? 4 / 16f : -4 / 16f;

				if (glow) {
					boolean vert = first ^ facing.getAxis()
						.isHorizontal();
					float longSide = yellow ? 1 : 4;
					float longSideGlow = yellow ? 2 : 5.125f;

					state.pieces.add(new Piece(AllPartialModels.SIGNAL_WHITE_CUBE, Pass.TRANSLUCENT, tx,
						vert ? longSide : 1, vert ? 1 : longSide, 1, 0xf000f0, false, 0, 0, 0));
					state.pieces.add(new Piece(
						first ? AllPartialModels.SIGNAL_RED_GLOW
							: yellow ? AllPartialModels.SIGNAL_YELLOW_GLOW : AllPartialModels.SIGNAL_WHITE_GLOW,
						Pass.ADDITIVE, tx, vert ? longSideGlow : 2, vert ? 2 : longSideGlow, 2, 0xf000f0, false, 0, 0,
						0));
				}

				state.pieces.add(new Piece(
					first ? AllPartialModels.SIGNAL_RED
						: yellow ? AllPartialModels.SIGNAL_YELLOW : AllPartialModels.SIGNAL_WHITE,
					Pass.ADDITIVE, tx, 1 + 1 / 16f, 1 + 1 / 16f, 1 + 1 / 16f, 0xF000F0, false, 0, 0, 0));
			}
			return;
		}

		for (boolean first : Iterate.trueAndFalse) {
			NixieTubeBlockEntity.ComputerSignal.TubeDisplay tubeDisplay =
				first ? be.computerSignal.first : be.computerSignal.second;
			if (tubeDisplay.blinkPeriod == 0
				|| tubeDisplay.blinkPeriod > 1 && renderTime % tubeDisplay.blinkPeriod < tubeDisplay.blinkOffTime)
				continue;

			boolean flip = first == invertTubes;
			float tx = flip ? 4 / 16f : -4 / 16f;

			if (glow) {
				boolean horiz = facing.getAxis()
					.isHorizontal();
				float width = horiz ? tubeDisplay.glowWidth : tubeDisplay.glowHeight;
				float height = horiz ? tubeDisplay.glowHeight : tubeDisplay.glowWidth;

				state.pieces.add(new Piece(AllPartialModels.SIGNAL_COMPUTER_WHITE_CUBE, Pass.TRANSLUCENT, tx, width,
					height, 1, 0xf000f0, false, 0, 0, 0));
				state.pieces.add(new Piece(AllPartialModels.SIGNAL_COMPUTER_WHITE_GLOW, Pass.ADDITIVE, tx,
					width + 1.125f, height + 1.125f, 2, 0xf000f0, true,
					Math.min(((tubeDisplay.r & 0xFF) * 6 + 256) >> 3, 255),
					Math.min(((tubeDisplay.g & 0xFF) * 6 + 256) >> 3, 255),
					Math.min(((tubeDisplay.b & 0xFF) * 6 + 256) >> 3, 255)));
			}

			state.pieces.add(new Piece(AllPartialModels.SIGNAL_COMPUTER_WHITE_BASE, Pass.ADDITIVE, tx, 1 + 1.25f / 16f,
				1 + 1.25f / 16f, 1 + 1.25f / 16f, 0xF000F0, true, 12, 12, 12));
			state.pieces.add(new Piece(AllPartialModels.SIGNAL_COMPUTER_WHITE, Pass.ADDITIVE, tx, 1 + 1 / 16f,
				1 + 1 / 16f, 1 + 1 / 16f, 0xF000F0, true, tubeDisplay.r, tubeDisplay.g, tubeDisplay.b));
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		ms.pushPose();
		var msr = TransformStack.of(ms);
		msr.center()
			.rotateYDegrees(state.yRot)
			.rotateZDegrees(state.zRot)
			.uncenter();

		if (state.signalMode) {
			submitSignal(state, ms, collector);
			ms.popPose();
			return;
		}

		msr.center();

		float scale = 1 / 20f;

		ms.pushPose();
		ms.translate(-4 / 16f, 0, 0);
		ms.scale(scale, -scale, scale);
		submitTube(ms, collector, state.firstString, state.height, state.brightColor, state.darkColor,
			state.firstFlicker);
		ms.popPose();

		ms.pushPose();
		ms.translate(4 / 16f, 0, 0);
		ms.scale(scale, -scale, scale);
		submitTube(ms, collector, state.secondString, state.height, state.brightColor, state.darkColor,
			state.secondFlicker);
		ms.popPose();

		ms.popPose();
	}

	private void submitSignal(State state, PoseStack ms, SubmitNodeCollector collector) {
		if (state.flipZ)
			TransformStack.of(ms)
				.center()
				.rotateZDegrees(180)
				.uncenter();

		// The panel sits at the block's origin; the lamps are placed relative to the tube centre.
		Piece panel = state.pieces.get(0);
		SuperBufferSubmit.submit(collector, ms, renderTypeFor(panel.pass()),
			CachedBuffers.partial(panel.model(), state.blockState)
				.light(panel.light()));

		ms.pushPose();
		ms.translate(1 / 2f, 7.5f / 16f, 1 / 2f);

		for (int i = 1; i < state.pieces.size(); i++) {
			Piece piece = state.pieces.get(i);
			ms.pushPose();
			ms.translate(piece.translateX(), 0, 0);

			// A fresh buffer per piece: drawing one consumes its transforms.
			SuperByteBuffer buffer = CachedBuffers.partial(piece.model(), state.blockState)
				.light(piece.light())
				.disableDiffuse();
			if (piece.tinted())
				buffer.color(piece.r(), piece.g(), piece.b(), 255);
			buffer.scale(piece.scaleX(), piece.scaleY(), piece.scaleZ());
			SuperBufferSubmit.submit(collector, ms, renderTypeFor(piece.pass()), buffer);

			ms.popPose();
		}

		ms.popPose();
	}

	private static RenderType renderTypeFor(Pass pass) {
		return switch (pass) {
			case SOLID -> net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock();
			case TRANSLUCENT -> net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock();
			case ADDITIVE -> RenderTypes.additive();
		};
	}

	/**
	 * Draws one digit, twice over, front and back.
	 *
	 * The old code flushed the font's white glyph batch after each string so the layers landed in order.
	 * Submission does its own ordering, so the flush has no counterpart and none is needed.
	 */
	public static void submitTube(PoseStack ms, SubmitNodeCollector collector, String c, float height,
		int brightColor, int darkColor, float flicker) {

		Font fontRenderer = Minecraft.getInstance().font;
		float charWidth = fontRenderer.width(c);
		float shadowOffset = .5f;
		int flickeringBrightColor = Color.mixColors(brightColor, darkColor, flicker / 4);

		ms.pushPose();
		ms.translate((charWidth - shadowOffset) / -2f, -height, 0);
		submitInWorldString(ms, collector, c, flickeringBrightColor);
		ms.pushPose();
		ms.translate(shadowOffset, shadowOffset, -1 / 16f);
		submitInWorldString(ms, collector, c, darkColor);
		ms.popPose();
		ms.popPose();

		ms.pushPose();
		ms.scale(-1, 1, 1);
		ms.translate((charWidth - shadowOffset) / -2f, -height, 0);
		submitInWorldString(ms, collector, c, darkColor);
		ms.pushPose();
		ms.translate(-shadowOffset, shadowOffset, -1 / 16f);
		submitInWorldString(ms, collector, c, Color.mixColors(darkColor, 0, .35f));
		ms.popPose();
		ms.popPose();
	}

	public static void submitInWorldString(PoseStack ms, SubmitNodeCollector collector, String c, int color) {
		collector.submitText(ms, 0, 0, FormattedCharSequence.forward(c, Style.EMPTY), false, Font.DisplayMode.NORMAL,
			LightCoordsUtil.FULL_BRIGHT, LegacyTextColor.adjust(color), 0, 0);
	}

	/**
	 * The immediate form of {@link #submitInWorldString} moved to {@code ContraptionControlsRenderer},
	 * its only remaining caller: the elevator floor display reuses this digit-drawing style but is
	 * still on the old contraption-actor contract (font-runtime blocked, out of scope here), so it
	 * still needs an immediate {@code MultiBufferSource} form. Nixie tubes themselves have no
	 * contraption-actor entry point of their own - this file no longer needs to carry one just because
	 * another renderer borrowed its style.
	 */

	@Override
	public int getViewDistance() {
		return 128;
	}

}
