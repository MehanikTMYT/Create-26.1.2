package com.simibubi.create.foundation.render;

import dev.engine_room.flywheel.api.material.CardinalLightingMode;
import dev.engine_room.flywheel.api.material.LightShader;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.material.LightShaders;
import dev.engine_room.flywheel.lib.material.SimpleMaterial;
import dev.engine_room.flywheel.lib.model.ModelUtil;
import dev.engine_room.flywheel.lib.model.baked.BlockModelBuilder;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.util.RendererReloadCache;

/**
 * Flywheel models built from Create's partial models, with Create's own lighting on them.
 *
 * <p>Flywheel 26.1 renamed its builder along with the model type it wraps - a partial model resolves
 * to a {@code BlockStateModel} now, not a {@code BakedModel} - and the material callback is keyed by
 * {@code ChunkSectionLayer} rather than a render type, because that is what a quad carries. The
 * lighting choices below are unchanged.
 */
public class SpecialModels {
	private static final RendererReloadCache<Key, Model> FLAT = new RendererReloadCache<>(it -> new BlockModelBuilder(it.partial.get())
		.materialFunc((chunkSectionLayer, shaded, ao) -> {
			var material = ModelUtil.getMaterial(chunkSectionLayer, shaded, ao);
			if (material == null) {
				return null;
			}
			return SimpleMaterial.builderOf(material)
				.light(it.light)
				.cardinalLightingMode(shaded ? it.cardinalLightingMode : CardinalLightingMode.OFF)
				.build();
		})
		.build());

	public static Model flatLit(PartialModel partial) {
		return FLAT.get(new Key(partial, LightShaders.FLAT, CardinalLightingMode.ENTITY));
	}

	public static Model smoothLit(PartialModel partial) {
		return FLAT.get(new Key(partial, LightShaders.SMOOTH, CardinalLightingMode.ENTITY));
	}

	public static Model flatChunk(PartialModel partial) {
		return FLAT.get(new Key(partial, LightShaders.FLAT, CardinalLightingMode.CHUNK));
	}

	public static Model chunkDiffuse(PartialModel partial) {
		return FLAT.get(new Key(partial, LightShaders.SMOOTH_WHEN_EMBEDDED, CardinalLightingMode.CHUNK));
	}

	private record Key(PartialModel partial, LightShader light, CardinalLightingMode cardinalLightingMode) {}
}
