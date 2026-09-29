package com.simibubi.create.foundation.model;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.client.model.quad.BakedNormals;

/**
 * Reading and rewriting the geometry of a single quad.
 *
 * <p>Until 26.1 a {@code BakedQuad} carried an {@code int[]} of packed vertex data laid out by
 * {@code DefaultVertexFormat.BLOCK}, and Create edited it in place after cloning the quad. 26.1
 * makes the quad an immutable record of four {@link Vector3fc} positions, four {@code long}-packed
 * UV pairs, a {@link BakedQuad.MaterialInfo} and NeoForge's baked normals and colours. There is no
 * vertex array and no setter, so the offsets, the stride and the clone-then-mutate pattern are all
 * gone; every operation here returns a new quad.
 */
public final class BakedQuadHelper {

	public static final int VERTEX_COUNT = BakedQuad.VERTEX_COUNT;

	private BakedQuadHelper() {}

	/** Maps the texture coordinates of every vertex. The commonest operation Create performs. */
	@FunctionalInterface
	public interface UvMapper {
		/**
		 * @param vertex the vertex index, 0-3
		 * @param u      the current interpolated atlas U
		 * @param v      the current interpolated atlas V
		 * @return the replacement UV, packed with {@link #packUv}
		 */
		long map(int vertex, float u, float v);
	}

	public static Vec3 getXYZ(BakedQuad quad, int vertex) {
		Vector3fc position = quad.position(vertex);
		return new Vec3(position.x(), position.y(), position.z());
	}

	public static float getU(BakedQuad quad, int vertex) {
		return UVPair.unpackU(quad.packedUV(vertex));
	}

	public static float getV(BakedQuad quad, int vertex) {
		return UVPair.unpackV(quad.packedUV(vertex));
	}

	public static long packUv(float u, float v) {
		return UVPair.pack(u, v);
	}

	public static TextureAtlasSprite getSprite(BakedQuad quad) {
		return quad.materialInfo()
			.sprite();
	}

	/**
	 * Per-vertex normal, unpacked from NeoForge's baked normals.
	 *
	 * <p>The packing is not the one Create used to write by hand: 26.1 puts x in the low byte and z
	 * in the high one, where the old vertex format had x highest. Going through
	 * {@link BakedNormals} rather than shifting bits keeps that difference from mattering.
	 */
	public static Vec3 getNormalXYZ(BakedQuad quad, int vertex) {
		int packed = quad.bakedNormals()
			.normal(vertex);
		return new Vec3(BakedNormals.unpackX(packed), BakedNormals.unpackY(packed), BakedNormals.unpackZ(packed));
	}

	/**
	 * A copy of the quad with every vertex's texture coordinates remapped. Material, positions,
	 * normals and colours are untouched - including {@code materialInfo().sprite()}, which the
	 * pre-26.1 code also left pointing at the original sprite when it shifted UVs onto another one.
	 * The UVs are absolute atlas coordinates, so the drawn texels follow the new coordinates either
	 * way; what stays with the original sprite is the animation and particle bookkeeping.
	 */
	public static BakedQuad mapUv(BakedQuad quad, UvMapper mapper) {
		long uv0 = mapper.map(0, getU(quad, 0), getV(quad, 0));
		long uv1 = mapper.map(1, getU(quad, 1), getV(quad, 1));
		long uv2 = mapper.map(2, getU(quad, 2), getV(quad, 2));
		long uv3 = mapper.map(3, getU(quad, 3), getV(quad, 3));
		return withGeometry(quad, quad.position0(), quad.position1(), quad.position2(), quad.position3(), uv0, uv1,
			uv2, uv3);
	}

	/** A copy of the quad with new positions and texture coordinates. */
	public static BakedQuad withGeometry(BakedQuad quad, Vector3fc p0, Vector3fc p1, Vector3fc p2, Vector3fc p3,
		long uv0, long uv1, long uv2, long uv3) {
		return new BakedQuad(p0, p1, p2, p3, uv0, uv1, uv2, uv3, quad.direction(), quad.materialInfo(),
			quad.bakedNormals(), quad.bakedColors());
	}

	/** A copy of the quad with new per-vertex normals. */
	public static BakedQuad withNormals(BakedQuad quad, Vec3 n0, Vec3 n1, Vec3 n2, Vec3 n3) {
		BakedNormals normals = BakedNormals.of(pack(n0), pack(n1), pack(n2), pack(n3));
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
			quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
			quad.materialInfo(), normals, quad.bakedColors());
	}

	/**
	 * A copy of the quad facing another way and, optionally, shaded differently. Both used to be
	 * constructor arguments of the quad; the facing still is, while shading moved into the material.
	 */
	public static BakedQuad withDirectionAndShade(BakedQuad quad, Direction direction, boolean shade) {
		BakedQuad.MaterialInfo material = quad.materialInfo();
		if (material.shade() != shade)
			material = new BakedQuad.MaterialInfo(material.sprite(), material.layer(), material.itemRenderType(),
				material.tintIndex(), shade, material.lightEmission(), material.ambientOcclusion());
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
			quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), direction, material,
			quad.bakedNormals(), quad.bakedColors());
	}

	/**
	 * A copy of the quad lit as if the block emitted light at the given level.
	 *
	 * <p>Replaces NeoForge's removed {@code QuadTransformers.settingMaxEmissivity}, which edited a
	 * vertex array in place. Emission is a material property in 26.1 and is applied per vertex by
	 * {@code QuadInstance#getLightCoordsWithEmission}.
	 */
	public static BakedQuad withLightEmission(BakedQuad quad, int lightEmission) {
		BakedQuad.MaterialInfo material = quad.materialInfo();
		if (material.lightEmission() == lightEmission)
			return quad;
		material = new BakedQuad.MaterialInfo(material.sprite(), material.layer(), material.itemRenderType(),
			material.tintIndex(), material.shade(), lightEmission, material.ambientOcclusion());
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
			quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(), material,
			quad.bakedNormals(), quad.bakedColors());
	}

	private static int pack(Vec3 normal) {
		return BakedNormals.pack((float) normal.x, (float) normal.y, (float) normal.z);
	}

	public static Vector3fc vec(Vec3 xyz) {
		return new Vector3f((float) xyz.x, (float) xyz.y, (float) xyz.z);
	}

}
