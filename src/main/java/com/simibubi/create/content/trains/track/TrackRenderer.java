package com.simibubi.create.content.trains.track;

import static com.simibubi.create.AllPartialModels.GIRDER_SEGMENT_BOTTOM;
import static com.simibubi.create.AllPartialModels.GIRDER_SEGMENT_MIDDLE;
import static com.simibubi.create.AllPartialModels.GIRDER_SEGMENT_TOP;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import net.minecraft.core.Direction.Axis;
import com.simibubi.create.content.trains.track.BezierConnection.GirderAngles;
import com.simibubi.create.content.trains.track.BezierConnection.SegmentAngles;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class TrackRenderer extends SafeBlockEntityRenderer<TrackBlockEntity, TrackRenderer.State> {

	/**
	 * One piece of curved track or girder, already placed.
	 *
	 * The transforms come from the connection's baked segments, which are worked out once when the curve
	 * is laid and do not change per frame. The light does change, and is sampled at each segment's own
	 * position while the level is readable.
	 */
	public record Piece(PartialModel model, Pose transform, int light) {
	}

	public static class State extends CreateBlockEntityRenderState {
		public final List<Piece> pieces = new ArrayList<>();
	}

	public TrackRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(TrackBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.pieces.clear();

		Level level = be.getLevel();
		if (VisualizationManager.supportsVisualization(level))
			return;

		be.connections.values()
			.forEach(bc -> extractBezierTurn(level, bc, state.pieces));
	}

	/** Collects every piece of one curved connection. */
	public static void extractBezierTurn(Level level, BezierConnection bc, List<Piece> out) {
		if (!bc.isPrimary())
			return;

		BlockPos bePosition = bc.bePositions.getFirst();
		SegmentAngles segment = bc.getBakedSegments();

		extractGirder(level, bc, out, bePosition);

		for (int i = 1; i < segment.length; i++) {
			int light = LevelRenderer.getLightCoords(level, segment.lightPosition[i].offset(bePosition));
			TrackMaterial.TrackModelHolder modelHolder = bc.getMaterial()
				.getModelHolder();

			out.add(new Piece(modelHolder.tie(), segment.tieTransform[i], light));

			for (boolean first : Iterate.trueAndFalse)
				out.add(new Piece(first ? modelHolder.leftSegment() : modelHolder.rightSegment(),
					segment.railTransforms[i].get(first), light));
		}
	}

	private static void extractGirder(Level level, BezierConnection bc, List<Piece> out, BlockPos tePosition) {
		if (!bc.hasGirder)
			return;

		GirderAngles segment = bc.getBakedGirders();

		for (int i = 1; i < segment.length; i++) {
			int light = LevelRenderer.getLightCoords(level, segment.lightPosition[i].offset(tePosition));

			for (boolean first : Iterate.trueAndFalse) {
				out.add(new Piece(GIRDER_SEGMENT_MIDDLE, segment.beams[i].get(first), light));

				for (boolean top : Iterate.trueAndFalse)
					out.add(new Piece(top ? GIRDER_SEGMENT_TOP : GIRDER_SEGMENT_BOTTOM, segment.beamCaps[i].get(top)
						.get(first), light));
			}
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.pieces.isEmpty())
			return;

		BlockState air = Blocks.AIR.defaultBlockState();

		ms.pushPose();
		for (Piece piece : state.pieces)
			// A fresh buffer per piece: drawing one consumes its transforms.
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.partial(piece.model(), air)
					.mulPose(piece.transform()
						.pose())
					.mulNormal(piece.transform()
						.normal())
					.light(piece.light()));
		ms.popPose();
	}

	public static Vec3 getModelAngles(Vec3 normal, Vec3 diff) {
		double diffX = diff.x();
		double diffY = diff.y();
		double diffZ = diff.z();
		double len = Mth.sqrt((float) (diffX * diffX + diffZ * diffZ));
		double yaw = Mth.atan2(diffX, diffZ);
		double pitch = Mth.atan2(len, diffY) - Math.PI * .5;

		Vec3 yawPitchNormal = VecHelper.rotate(VecHelper.rotate(new Vec3(0, 1, 0), AngleHelper.deg(pitch), Axis.X),
			AngleHelper.deg(yaw), Axis.Y);
		double signum = Math.signum(yawPitchNormal.dot(normal));
		if (Math.abs(signum) < 0.5f)
			signum = yawPitchNormal.distanceToSqr(normal) < 0.5f ? -1 : 1;
		double dot = diff.cross(normal)
			.normalize()
			.dot(yawPitchNormal);
		double roll = Math.acos(Mth.clamp(dot, -1, 1)) * signum;

		return new Vec3(pitch, yaw, roll);
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * A curved connection is drawn from the block entity at one end and reaches all the way to the other.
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
