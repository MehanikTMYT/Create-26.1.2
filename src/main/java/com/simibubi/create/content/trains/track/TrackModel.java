package com.simibubi.create.content.trains.track;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import com.simibubi.create.foundation.model.BakedQuadHelper;
import com.simibubi.create.foundation.model.QuadMappingPart;

import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.model.data.ModelData;

/**
 * Tilts a track segment to the slope its block entity reports.
 *
 * <p>The transform itself is untouched - the same offsets, the same rotation order, the same
 * diagonal pivot. Only the plumbing moved: the tilt arrives through {@link ModelData} read from the
 * level rather than through a {@code getQuads} parameter, and a tilted quad is a new record rather
 * than a cloned vertex array.
 */
public class TrackModel extends DelegateBlockStateModel {

	public TrackModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		ModelData data = level.getModelData(pos);
		if (!data.has(TrackBlockEntityTilt.ASCENDING_PROPERTY)) {
			delegate.collectParts(level, pos, state, random, parts);
			return;
		}

		double angleIn = data.get(TrackBlockEntityTilt.ASCENDING_PROPERTY);
		double angle = Math.abs(angleIn);
		boolean flip = angleIn < 0;

		TrackShape trackShape = state.getValue(TrackBlock.SHAPE);
		double hAngle = switch (trackShape) {
			case XO -> 0;
			case PD -> 45;
			case ZO -> 90;
			case ND -> 135;
			default -> 0;
		};

		Vec3 verticalOffset = new Vec3(0, -0.25, 0);
		Vec3 diagonalRotationPoint =
			(trackShape == TrackShape.ND || trackShape == TrackShape.PD) ? new Vec3((Mth.SQRT_OF_TWO - 1) / 2, 0, 0)
				: Vec3.ZERO;

		UnaryOperator<Vec3> transform = v -> {
			v = v.add(verticalOffset);
			v = VecHelper.rotateCentered(v, hAngle, Axis.Y);
			v = v.add(diagonalRotationPoint);
			v = VecHelper.rotate(v, angle, Axis.Z);
			v = v.subtract(diagonalRotationPoint);
			v = VecHelper.rotateCentered(v, -hAngle + (flip ? 180 : 0), Axis.Y);
			v = v.subtract(verticalOffset);
			return v;
		};

		List<BlockStateModelPart> collected = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, collected);
		for (BlockStateModelPart part : collected)
			parts.add(QuadMappingPart.of(part, quad -> tilt(quad, transform)));
	}

	private static BakedQuad tilt(BakedQuad quad, UnaryOperator<Vec3> transform) {
		return BakedQuadHelper.withGeometry(quad,
			BakedQuadHelper.vec(transform.apply(BakedQuadHelper.getXYZ(quad, 0))),
			BakedQuadHelper.vec(transform.apply(BakedQuadHelper.getXYZ(quad, 1))),
			BakedQuadHelper.vec(transform.apply(BakedQuadHelper.getXYZ(quad, 2))),
			BakedQuadHelper.vec(transform.apply(BakedQuadHelper.getXYZ(quad, 3))),
			quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3());
	}

}
