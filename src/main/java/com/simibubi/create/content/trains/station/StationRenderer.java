package com.simibubi.create.content.trains.station;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.depot.DepotItems;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.content.logistics.depot.DepotRenderer;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackOverlayRenderState;
import com.simibubi.create.content.trains.track.TrackOverlayRenderer;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.Transform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class StationRenderer extends SafeBlockEntityRenderer<StationBlockEntity, StationRenderer.State> {

	private static final int COLOR_WHEN_VALID = 0x96B5FF;
	private static final int COLOR_WHEN_CARRIAGE = 0xCAFF96;

	/**
	 * A station draws four separate things, and each of them reads something the submission phase cannot.
	 *
	 * A station platform holds items exactly the way a depot does, so it owns the depot's item list rather
	 * than repeating the layout.
	 */
	public static class State extends CreateBlockEntityRenderState {
		public final DepotItems items = new DepotItems();

		public boolean drawFlag;
		public PartialModel flag;
		public int flagYRot;
		public boolean flagFlipped;
		public float flagProgress;

		public Vec3i overlayOffset = Vec3i.ZERO;
		public final TrackOverlayRenderState overlay = new TrackOverlayRenderState();

		public boolean drawAssembly;
		public BlockState trackState = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		public PartialModel assemblyOverlay;
		public final Matrix4f assemblyTransform = new Matrix4f();
		/** Tint per assembly step, or -1 where nothing is drawn. */
		public int[] assemblyColors = new int[0];
		/** Light sampled at each assembly step's own position. */
		public int[] assemblyLights = new int[0];
	}

	private final ItemModelResolver itemModelResolver;

	public StationRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(StationBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.drawFlag = false;
		state.drawAssembly = false;
		state.overlay.clear();

		DepotRenderer.extractItemsOf(be, state.items, partialTicks, cameraPosition, be.depotBehaviour,
			itemModelResolver);

		BlockPos pos = be.getBlockPos();
		TrackTargetingBehaviour<GlobalStation> target = be.edgePoint;
		BlockPos targetPosition = target.getGlobalPosition();
		Level level = be.getLevel();

		BlockState trackState = level.getBlockState(targetPosition);
		Block block = trackState.getBlock();
		if (!(block instanceof ITrackBlock track))
			return;

		GlobalStation station = be.getStation();
		boolean isAssembling = be.getBlockState()
			.getValue(StationBlock.ASSEMBLING);

		if (!isAssembling || (station == null || station.getPresentTrain() != null) && !be.isVirtual()) {
			extractFlag(be, state, partialTicks,
				be.flag.getValue(partialTicks) > 0.75f ? AllPartialModels.STATION_ON : AllPartialModels.STATION_OFF);
			state.overlayOffset = targetPosition.subtract(pos);
			TrackOverlayRenderer.extract(level, targetPosition, target.getTargetDirection(), target.getTargetBezier(),
				RenderedTrackOverlayType.STATION, 1, state.overlay);
			return;
		}

		extractFlag(be, state, partialTicks, AllPartialModels.STATION_ASSEMBLE);

		Direction direction = be.assemblyDirection;

		if (be.isVirtual() && be.bogeyLocations == null)
			be.refreshAssemblyInfo();

		if (direction == null || be.assemblyLength == 0 || be.bogeyLocations == null)
			return;

		// prepareAssemblyOverlay both picks the model and places it, so it runs against a stack that starts
		// at identity and only the matrix it leaves behind is carried across.
		PoseStack scratch = new PoseStack();
		PartialModel assemblyOverlay =
			track.prepareAssemblyOverlay(level, targetPosition, trackState, direction, scratch);

		state.drawAssembly = true;
		state.trackState = trackState;
		state.assemblyOverlay = assemblyOverlay;
		state.assemblyTransform.set(scratch.last()
			.pose());
		state.overlayOffset = targetPosition.subtract(pos);

		int length = be.assemblyLength;
		if (state.assemblyColors.length != length) {
			state.assemblyColors = new int[length];
			state.assemblyLights = new int[length];
		}

		MutableBlockPos currentPos = targetPosition.mutable();
		currentPos.move(direction, 1);

		for (int i = 0; i < length; i++) {
			int valid = be.isValidBogeyOffset(i) ? COLOR_WHEN_VALID : -1;
			for (int j : be.bogeyLocations)
				if (i == j) {
					valid = COLOR_WHEN_CARRIAGE;
					break;
				}
			state.assemblyColors[i] = valid;
			state.assemblyLights[i] = valid == -1 ? 0 : LevelRenderer.getLightCoords(level, currentPos);
			currentPos.move(direction);
		}
	}

	private static void extractFlag(StationBlockEntity be, State state, float partialTicks, PartialModel flag) {
		if (!be.resolveFlagAngle())
			return;
		state.drawFlag = true;
		state.flag = flag;
		state.flagYRot = be.flagYRot;
		state.flagFlipped = be.flagFlipped;
		state.flagProgress = flagProgress(be, partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		DepotRenderer.submitItemsOf(state.items, ms, collector, state.lightCoords);

		if (state.drawFlag)
			submitFlag(state, ms, collector);

		if (state.overlay.present) {
			ms.pushPose();
			TransformStack.of(ms)
				.translate(state.overlayOffset);
			TrackOverlayRenderer.submit(state.overlay, ms, collector);
			ms.popPose();
		}

		if (!state.drawAssembly)
			return;

		ms.pushPose();
		ms.translate(state.overlayOffset.getX(), state.overlayOffset.getY(), state.overlayOffset.getZ());
		ms.mulPose(state.assemblyTransform);
		ms.translate(0, 0, 1);

		for (int i = 0; i < state.assemblyColors.length; i++) {
			int valid = state.assemblyColors[i];
			if (valid != -1) {
				// A fresh buffer per step: drawing one consumes its transforms.
				SuperByteBuffer sbb = CachedBuffers.partial(state.assemblyOverlay, state.trackState);
				sbb.color(valid);
				sbb.light(state.assemblyLights[i]);
				SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), sbb);
			}
			ms.translate(0, 0, 1);
		}

		ms.popPose();
	}

	private static void submitFlag(State state, PoseStack ms, SubmitNodeCollector collector) {
		SuperByteBuffer flagBB = CachedBuffers.partial(state.flag, state.blockState);
		transformFlag(flagBB, state.flagProgress, state.flagYRot, state.flagFlipped);
		flagBB.translate(0.5f / 16, 0, 0)
			.rotateYDegrees(state.flagFlipped ? 0 : 180)
			.translate(-0.5f / 16, 0, 0)
			.light(state.lightCoords);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), flagBB);
	}

	public static float flagProgress(StationBlockEntity be, float partialTicks) {
		float value = be.flag.getValue(partialTicks);
		float progress = (float) (Math.pow(Math.min(value * 5, 1), 2));
		if (be.flag.getChaseTarget() > 0 && !be.flag.settled() && progress == 1) {
			float wiggleProgress = (value - .2f) / .8f;
			progress += (Math.sin(wiggleProgress * (2 * Mth.PI) * 4) / 8f) / Math.max(1, 8f * wiggleProgress);
		}
		return progress;
	}

	/**
	 * The screen still holds a live block entity, so it keeps the form that takes one.
	 *
	 * Two overloads because SuperByteBuffer no longer extends Flywheel's Transform: catnip/common has no
	 * Flywheel dependency, so the algebra was restored on SuperByteBuffer itself rather than inherited.
	 */
	public static void transformFlag(Transform<?> flag, StationBlockEntity be, float partialTicks, int yRot,
									 boolean flipped) {
		transformFlag(flag, flagProgress(be, partialTicks), yRot, flipped);
	}

	public static void transformFlag(Transform<?> flag, float progress, int yRot, boolean flipped) {
		float nudge = 1 / 512f;
		flag.center()
			.rotateYDegrees(yRot)
			.translate(nudge, 9.5f / 16f, flipped ? 14f / 16f - nudge : 2f / 16f + nudge)
			.uncenter()
			.rotateXDegrees((flipped ? 1 : -1) * (progress * 90 + 270));
	}

	public static void transformFlag(SuperByteBuffer flag, float progress, int yRot, boolean flipped) {
		float nudge = 1 / 512f;
		flag.center()
			.rotateYDegrees(yRot)
			.translate(nudge, 9.5f / 16f, flipped ? 14f / 16f - nudge : 2f / 16f + nudge)
			.uncenter()
			.rotateXDegrees((flipped ? 1 : -1) * (progress * 90 + 270));
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * Assembly overlays run the whole length of a train away from the station block, so the station has
	 * always had to keep drawing once its own block leaves the frustum.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 96 * 2;
	}

}
