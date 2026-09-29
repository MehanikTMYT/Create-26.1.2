package com.simibubi.create.foundation.model;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;

/**
 * One part of a model, with every quad passed through a function.
 *
 * <p>This is the shape almost all of Create's custom block models take: keep the geometry a vanilla
 * model produced and rewrite the texture coordinates of selected faces. Before 26.1 they did it by
 * overriding {@code getQuads} and editing a cloned quad's vertex array; a model now hands out
 * {@link BlockStateModelPart}s whose quads are immutable records, so the rewrite happens here, once,
 * as the part is built.
 *
 * <p>The mapper may return the quad it was given to leave it alone.
 */
public record QuadMappingPart(BlockStateModelPart delegate, List<BakedQuad> unculled,
	List<List<BakedQuad>> culled, @Nullable Boolean forceAmbientOcclusion) implements BlockStateModelPart {

	public static QuadMappingPart of(BlockStateModelPart delegate, UnaryOperator<BakedQuad> mapper) {
		return of(delegate, mapper, null);
	}

	/**
	 * @param forceAmbientOcclusion {@code null} to keep the delegate's answer, otherwise the answer to
	 *                              give. The component is not called {@code ambientOcclusion} because
	 *                              the record accessor would then clash with NeoForge's
	 *                              {@code ambientOcclusion()}, which returns a {@code TriState}.
	 */
	public static QuadMappingPart of(BlockStateModelPart delegate, UnaryOperator<BakedQuad> mapper,
		@Nullable Boolean forceAmbientOcclusion) {
		List<List<BakedQuad>> culled = new ArrayList<>(Direction.values().length);
		for (Direction direction : Direction.values())
			culled.add(map(delegate.getQuads(direction), mapper));
		return new QuadMappingPart(delegate, map(delegate.getQuads(null), mapper), culled, forceAmbientOcclusion);
	}

	private static List<BakedQuad> map(List<BakedQuad> quads, UnaryOperator<BakedQuad> mapper) {
		int size = quads.size();
		if (size == 0)
			return List.of();
		List<BakedQuad> mapped = new ArrayList<>(size);
		for (int i = 0; i < size; i++)
			mapped.add(mapper.apply(quads.get(i)));
		return mapped;
	}

	@Override
	public List<BakedQuad> getQuads(@Nullable Direction direction) {
		return direction == null ? unculled : culled.get(direction.get3DDataValue());
	}

	@Override
	@SuppressWarnings("deprecation")
	public boolean useAmbientOcclusion() {
		return forceAmbientOcclusion != null ? forceAmbientOcclusion : delegate.useAmbientOcclusion();
	}

	@Override
	public Material.Baked particleMaterial() {
		return delegate.particleMaterial();
	}

	@Override
	public int materialFlags() {
		return delegate.materialFlags();
	}

}
