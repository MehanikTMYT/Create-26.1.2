package com.simibubi.create.foundation.model;

import static net.createmod.catnip.api.client.render.SpriteShiftEntry.getUnInterpolatedU;
import static net.createmod.catnip.api.client.render.SpriteShiftEntry.getUnInterpolatedV;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Create's runtime block geometry: cropping a quad, and re-skinning a whole model.
 *
 * <p>Both used to operate on baked models. 26.1 has neither the object nor the mutability they
 * relied on: a model is a {@link BlockStateModel} that hands out {@link BlockStateModelPart}s on
 * request, and a part hands out immutable {@link BakedQuad} records. So the re-skin no longer
 * wraps a template in a {@code SimpleBakedModel}; it collects the template's parts once, rebuilds
 * their quads with new texture coordinates, and returns a model that replays the result.
 */
public class BakedModelHelper {

	/** Create's historical variant seed for model generation. */
	public static final long VARIANT_SEED = 42L;

	/**
	 * Clamps a quad into {@code crop} and translates it by {@code move}, re-interpolating the
	 * texture coordinates so the visible texels follow the geometry rather than stretching.
	 */
	public static BakedQuad cropAndMove(BakedQuad quad, TextureAtlasSprite sprite, AABB crop, Vec3 move) {
		Vec3 xyz0 = BakedQuadHelper.getXYZ(quad, 0);
		Vec3 xyz1 = BakedQuadHelper.getXYZ(quad, 1);
		Vec3 xyz2 = BakedQuadHelper.getXYZ(quad, 2);
		Vec3 xyz3 = BakedQuadHelper.getXYZ(quad, 3);

		Vec3 uAxis = xyz3.add(xyz2)
			.scale(.5);
		Vec3 vAxis = xyz1.add(xyz2)
			.scale(.5);
		Vec3 center = xyz3.add(xyz2)
			.add(xyz0)
			.add(xyz1)
			.scale(.25);

		float u0 = BakedQuadHelper.getU(quad, 0);
		float u3 = BakedQuadHelper.getU(quad, 3);
		float v0 = BakedQuadHelper.getV(quad, 0);
		float v1 = BakedQuadHelper.getV(quad, 1);

		float uScale = (float) Math
			.round((getUnInterpolatedU(sprite, u3) - getUnInterpolatedU(sprite, u0)) / xyz3.distanceTo(xyz0));
		float vScale = (float) Math
			.round((getUnInterpolatedV(sprite, v1) - getUnInterpolatedV(sprite, v0)) / xyz1.distanceTo(xyz0));

		if (uScale == 0) {
			float v3 = BakedQuadHelper.getV(quad, 3);
			float u1 = BakedQuadHelper.getU(quad, 1);
			uAxis = xyz1.add(xyz2)
				.scale(.5);
			vAxis = xyz3.add(xyz2)
				.scale(.5);
			uScale = (float) Math
				.round((getUnInterpolatedU(sprite, u1) - getUnInterpolatedU(sprite, u0)) / xyz1.distanceTo(xyz0));
			vScale = (float) Math
				.round((getUnInterpolatedV(sprite, v3) - getUnInterpolatedV(sprite, v0)) / xyz3.distanceTo(xyz0));
		}

		uAxis = uAxis.subtract(center)
			.normalize();
		vAxis = vAxis.subtract(center)
			.normalize();

		Vec3 min = new Vec3(crop.minX, crop.minY, crop.minZ);
		Vec3 max = new Vec3(crop.maxX, crop.maxY, crop.maxZ);

		Vector3fc[] positions = new Vector3fc[BakedQuadHelper.VERTEX_COUNT];
		long[] uvs = new long[BakedQuadHelper.VERTEX_COUNT];

		for (int vertex = 0; vertex < BakedQuadHelper.VERTEX_COUNT; vertex++) {
			Vec3 xyz = BakedQuadHelper.getXYZ(quad, vertex);
			Vec3 newXyz = VecHelper.componentMin(max, VecHelper.componentMax(xyz, min));
			Vec3 diff = newXyz.subtract(xyz);

			float u = BakedQuadHelper.getU(quad, vertex);
			float v = BakedQuadHelper.getV(quad, vertex);

			if (diff.lengthSqr() > 0) {
				float uDiff = (float) uAxis.dot(diff) * uScale;
				float vDiff = (float) vAxis.dot(diff) * vScale;
				u = sprite.getU(getUnInterpolatedU(sprite, u) + uDiff);
				v = sprite.getV(getUnInterpolatedV(sprite, v) + vDiff);
			}

			positions[vertex] = BakedQuadHelper.vec(newXyz.add(move));
			uvs[vertex] = BakedQuadHelper.packUv(u, v);
		}

		return BakedQuadHelper.withGeometry(quad, positions[0], positions[1], positions[2], positions[3], uvs[0],
			uvs[1], uvs[2], uvs[3]);
	}

	/**
	 * A copy of {@code template} whose quads are drawn from different sprites.
	 *
	 * <p>The swapper is consulted per sprite and may return {@code null} to leave that sprite alone.
	 * The parts are collected once, with the historical {@code 42L} seed, and the result replays
	 * them: a re-skinned model is a fixed piece of geometry, so it does not re-roll variants.
	 */
	public static BlockStateModel generateModel(BlockStateModel template, UnaryOperator<TextureAtlasSprite> spriteSwapper) {
		List<BlockStateModelPart> templateParts = new ArrayList<>();
		template.collectParts(RandomSource.create(VARIANT_SEED), templateParts);

		List<BlockStateModelPart> parts = new ArrayList<>(templateParts.size());
		for (BlockStateModelPart part : templateParts)
			parts.add(RetexturedPart.of(part, spriteSwapper));

		Material.Baked particle = template.particleMaterial();
		TextureAtlasSprite swappedParticle = spriteSwapper.apply(particle.sprite());
		if (swappedParticle != null)
			particle = new Material.Baked(swappedParticle, particle.forceTranslucent());

		return new RetexturedModel(parts, particle, template.materialFlags());
	}

	public static List<BakedQuad> swapSprites(List<BakedQuad> quads, UnaryOperator<TextureAtlasSprite> spriteSwapper) {
		List<BakedQuad> newQuads = new ArrayList<>(quads);
		int size = quads.size();
		for (int i = 0; i < size; i++) {
			BakedQuad quad = quads.get(i);
			TextureAtlasSprite sprite = BakedQuadHelper.getSprite(quad);
			TextureAtlasSprite newSprite = spriteSwapper.apply(sprite);
			if (newSprite == null || sprite == newSprite)
				continue;

			newQuads.set(i, BakedQuadHelper.mapUv(quad, (vertex, u, v) -> BakedQuadHelper
				.packUv(newSprite.getU(getUnInterpolatedU(sprite, u)), newSprite.getV(getUnInterpolatedV(sprite, v)))));
		}
		return newQuads;
	}

	/**
	 * One part of a re-skinned model: the template part's quads, re-interpolated onto other sprites.
	 * Everything the part reports about itself - ambient occlusion, particle, material flags - comes
	 * straight from the template, because swapping a sprite does not change any of them.
	 */
	private record RetexturedPart(Map<Direction, List<BakedQuad>> culled, List<BakedQuad> unculled,
		BlockStateModelPart template) implements BlockStateModelPart {

		static RetexturedPart of(BlockStateModelPart template, UnaryOperator<TextureAtlasSprite> spriteSwapper) {
			Map<Direction, List<BakedQuad>> culled = new EnumMap<>(Direction.class);
			for (Direction cullFace : Iterate.directions)
				culled.put(cullFace, swapSprites(template.getQuads(cullFace), spriteSwapper));
			return new RetexturedPart(culled, swapSprites(template.getQuads(null), spriteSwapper), template);
		}

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			return direction == null ? unculled : culled.get(direction);
		}

		@Override
		@SuppressWarnings("deprecation")
		public boolean useAmbientOcclusion() {
			return template.useAmbientOcclusion();
		}

		@Override
		public Material.Baked particleMaterial() {
			return template.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return template.materialFlags();
		}
	}

	/**
	 * A model with nothing to resolve: fixed parts, produced once. It answers the level-aware
	 * overloads with the same parts it answers the plain ones with, because the geometry was already
	 * fixed when the template was collected.
	 */
	private record RetexturedModel(List<BlockStateModelPart> parts, Material.Baked particle, int materialFlags)
		implements BlockStateModel {

		@Override
		@SuppressWarnings("deprecation")
		public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
			output.addAll(parts);
		}

		@Override
		public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			List<BlockStateModelPart> output) {
			output.addAll(parts);
		}

		@Override
		public Material.Baked particleMaterial() {
			return particle;
		}

		@Override
		public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
			return particle;
		}

		@Override
		public int materialFlags() {
			return materialFlags;
		}

		@Override
		public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
			return materialFlags;
		}
	}

}
