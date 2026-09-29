package com.simibubi.create.content.processing.burner;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.animation.LerpedFloat;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BlazeBurnerRenderer extends SafeBlockEntityRenderer<BlazeBurnerBlockEntity, BlazeBurnerRenderer.State> {

	/** Which part of the burner a piece is, and therefore how it is placed. */
	public enum Kind {
		HEAD, GOGGLES, HAT_SMALL, HAT_BIG, RODS, FLAME
	}

	/** One piece of the burner, with the height it bobs to already worked out. */
	public record Piece(PartialModel model, Kind kind, float translateY, float uScroll, float vScroll) {
	}

	/**
	 * Which pieces the burner shows and where they sit.
	 *
	 * The bob, the flame's scroll and the head's turn all come from the world clock and the block entity's
	 * own animation, so the list is built during extraction and simply placed afterwards.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public boolean draw;
		public float horizontalAngle;
		public HeatLevel heatLevel = HeatLevel.NONE;
		public final List<Piece> pieces = new ArrayList<>();
	}

	public BlazeBurnerRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(BlazeBurnerBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.pieces.clear();
		state.draw = false;

		HeatLevel heatLevel = be.getHeatLevelFromBlock();
		if (heatLevel == HeatLevel.NONE)
			return;

		float animation = be.headAnimation.getValue(partialTicks) * .175f;
		float horizontalAngle = AngleHelper.rad(be.headAngle.getValue(partialTicks));
		boolean canDrawFlame = heatLevel.isAtLeast(HeatLevel.FADING);
		boolean drawGoggles = be.goggles;
		PartialModel drawHat =
			be.hat ? AllPartialModels.TRAIN_HAT : be.stockKeeper ? AllPartialModels.LOGISTICS_HAT : null;

		state.draw = true;
		state.horizontalAngle = horizontalAngle;
		state.heatLevel = heatLevel;
		collectPieces(state.pieces, be.getLevel(), heatLevel, animation, canDrawFlame, drawGoggles, drawHat,
			be.hashCode());
	}

	/**
	 * Works out the burner's pieces for a frame.
	 *
	 * Shared by both callers: the block entity extracts once per frame, and the contraption pipeline -
	 * which still draws immediately inside a level-render pass - calls it at draw time. The geometry lives
	 * here only, so the two cannot drift apart.
	 */
	public static void collectPieces(List<Piece> out, Level level, HeatLevel heatLevel, float animation,
		boolean canDrawFlame, boolean drawGoggles, @Nullable PartialModel drawHat, int hashCode) {

		boolean blockAbove = animation > 0.125f;
		float time = AnimationTime.getRenderTime(level);
		float renderTick = time + (hashCode % 13) * 16f;
		float offsetMult = heatLevel.isAtLeast(HeatLevel.FADING) ? 64 : 16;
		float offset = Mth.sin((float) ((renderTick / 16f) % (2 * Math.PI))) / offsetMult;
		float offset1 = Mth.sin((float) ((renderTick / 16f + Math.PI) % (2 * Math.PI))) / offsetMult;
		float offset2 = Mth.sin((float) ((renderTick / 16f + Math.PI / 2) % (2 * Math.PI))) / offsetMult;
		float headY = offset - (animation * .75f);

		PartialModel blazeModel = getBlazeModel(heatLevel, blockAbove);
		out.add(new Piece(blazeModel, Kind.HEAD, headY, 0, 0));

		if (drawGoggles) {
			PartialModel gogglesModel = blazeModel == AllPartialModels.BLAZE_INERT
				? AllPartialModels.BLAZE_GOGGLES_SMALL : AllPartialModels.BLAZE_GOGGLES;
			out.add(new Piece(gogglesModel, Kind.GOGGLES, headY + 8 / 16f, 0, 0));
		}

		if (drawHat != null)
			out.add(new Piece(drawHat, blazeModel == AllPartialModels.BLAZE_INERT ? Kind.HAT_SMALL : Kind.HAT_BIG,
				headY, 0, 0));

		if (heatLevel.isAtLeast(HeatLevel.FADING)) {
			PartialModel rodsModel = heatLevel == HeatLevel.SEETHING ? AllPartialModels.BLAZE_BURNER_SUPER_RODS
				: AllPartialModels.BLAZE_BURNER_RODS;
			PartialModel rodsModel2 = heatLevel == HeatLevel.SEETHING ? AllPartialModels.BLAZE_BURNER_SUPER_RODS_2
				: AllPartialModels.BLAZE_BURNER_RODS_2;
			out.add(new Piece(rodsModel, Kind.RODS, offset1 + animation + .125f, 0, 0));
			out.add(new Piece(rodsModel2, Kind.RODS, offset2 + animation - 3 / 16f, 0, 0));
		}

		if (!canDrawFlame || !blockAbove)
			return;

		SpriteShiftEntry spriteShift =
			heatLevel == HeatLevel.SEETHING ? AllSpriteShifts.SUPER_BURNER_FLAME : AllSpriteShifts.BURNER_FLAME;

		float spriteWidth = spriteShift.getTarget()
			.getU1()
			- spriteShift.getTarget()
				.getU0();
		float spriteHeight = spriteShift.getTarget()
			.getV1()
			- spriteShift.getTarget()
				.getV0();

		float speed = 1 / 32f + 1 / 64f * heatLevel.ordinal();

		double vScroll = speed * time;
		vScroll = vScroll - Math.floor(vScroll);
		vScroll = vScroll * spriteHeight / 2;

		double uScroll = speed * time / 2;
		uScroll = uScroll - Math.floor(uScroll);
		uScroll = uScroll * spriteWidth / 2;

		out.add(new Piece(AllPartialModels.BLAZE_BURNER_FLAME, Kind.FLAME, 0, (float) uScroll, (float) vScroll));
	}

	/** Cuts and places one piece. A fresh buffer every time: drawing one consumes its transforms. */
	public static SuperByteBuffer buildPiece(Piece piece, BlockState blockState, HeatLevel heatLevel,
		float horizontalAngle, @Nullable PoseStack modelTransform) {

		// Deferred-safe: a burner's pieces are submitted, and two burners in view would otherwise
		// transform one shared buffer twice before either draw ran.
		SuperByteBuffer buffer = CachedBuffers.deferredPartial(piece.model(), blockState);
		if (modelTransform != null)
			buffer.transform(modelTransform);

		switch (piece.kind()) {
			case HEAD, GOGGLES -> buffer.translate(0, piece.translateY(), 0)
				.rotateCentered(horizontalAngle, Direction.UP);
			case RODS -> buffer.translate(0, piece.translateY(), 0);
			case HAT_SMALL -> buffer.translate(0, piece.translateY(), 0)
				.translateY(0.5f)
				.center()
				.scale(0.75f)
				.uncenter()
				.rotateCentered(horizontalAngle + Mth.PI, Direction.UP)
				.translate(0.5f, 0, 0.5f);
			case HAT_BIG -> buffer.translate(0, piece.translateY(), 0)
				.translateY(0.75f)
				.rotateCentered(horizontalAngle + Mth.PI, Direction.UP)
				.translate(0.5f, 0, 0.5f);
			case FLAME -> {
				SpriteShiftEntry spriteShift = heatLevel == HeatLevel.SEETHING ? AllSpriteShifts.SUPER_BURNER_FLAME
					: AllSpriteShifts.BURNER_FLAME;
				buffer.shiftUVScrolling(spriteShift, piece.uScroll(), piece.vScroll())
					.rotateCentered(horizontalAngle, Direction.UP);
			}
		}

		return buffer.light(LightCoordsUtil.FULL_BRIGHT);
	}

	public static RenderType renderTypeFor(Kind kind) {
		return switch (kind) {
			case HAT_SMALL, HAT_BIG, FLAME -> RenderTypes.cutoutMovingBlock();
			default -> RenderTypes.solidMovingBlock();
		};
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		ms.pushPose();
		for (Piece piece : state.pieces)
			SuperBufferSubmit.submit(collector, ms, renderTypeFor(piece.kind()),
				buildPiece(piece, state.blockState, state.heatLevel, state.horizontalAngle, null));
		ms.popPose();
	}

	/** The contraption pipeline, which still owns a buffer source of its own. */
	/**
	 * The blaze burner as it is mounted on a contraption.
	 *
	 * <p>The pieces are assembled here and then simply placed, which is the same split the block
	 * entity already uses - so the two paths share {@code collectPieces}, {@code buildPiece} and
	 * {@code renderTypeFor} rather than each owning a copy. What they do not share is a gameplay
	 * owner: the mounted burner reads its goggles and hat out of the contraption's serialised block
	 * entity data, and its head angle off a chaser the behaviour steps.
	 */
	public static BurnerActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame, LerpedFloat headAngle, boolean conductor) {
		HeatLevel heatLevel = BlazeBurnerBlock.getHeatLevelOf(context.state);
		if (heatLevel == HeatLevel.NONE)
			return null;
		if (!heatLevel.isAtLeast(HeatLevel.FADING))
			heatLevel = HeatLevel.FADING;

		BurnerActorState state = new BurnerActorState();
		state.frame = frame;
		state.blockState = context.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);
		state.heatLevel = heatLevel;
		state.horizontalAngle = AngleHelper.rad(headAngle.getValue(frame.partialTicks()));

		boolean drawGoggles = context.blockEntityData.contains("Goggles");
		boolean drawHat = conductor || context.blockEntityData.contains("TrainHat");
		collectPieces(state.pieces, context.world, heatLevel, 0, false, drawGoggles,
			drawHat ? AllPartialModels.TRAIN_HAT : null, context.hashCode());
		return state;
	}

	public static void submitInContraption(BurnerActorState state, PoseStack ms, SubmitNodeCollector collector) {
		for (Piece piece : state.pieces) {
			// buildPiece produces a fresh buffer per call, so each deferred draw gets its own.
			SuperByteBuffer built =
				buildPiece(piece, state.blockState, state.heatLevel, state.horizontalAngle, state.frame.toPoseStack());
			built.light(state.lightCoords)
				.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
			SuperBufferSubmit.submit(collector, ms, renderTypeFor(piece.kind()), built);
		}
	}

	/** @see #extractInContraption */
	public static class BurnerActorState extends ActorRenderState {
		public HeatLevel heatLevel = HeatLevel.NONE;
		public float horizontalAngle;
		public final List<Piece> pieces = new ArrayList<>();
	}

	public static PartialModel getBlazeModel(HeatLevel heatLevel, boolean blockAbove) {
		if (heatLevel.isAtLeast(HeatLevel.SEETHING)) {
			return blockAbove ? AllPartialModels.BLAZE_SUPER_ACTIVE : AllPartialModels.BLAZE_SUPER;
		} else if (heatLevel.isAtLeast(HeatLevel.FADING)) {
			return blockAbove && heatLevel.isAtLeast(HeatLevel.KINDLED) ? AllPartialModels.BLAZE_ACTIVE
				: AllPartialModels.BLAZE_IDLE;
		} else {
			return AllPartialModels.BLAZE_INERT;
		}
	}

}
