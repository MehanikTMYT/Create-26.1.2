package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.simibubi.create.foundation.model.BlockModelLayers;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

/**
 * Freezes the reduction that replaced the removed {@code BakedModel#getRenderTypes} set.
 *
 * <p>Create used to take the frontmost layer a model declared, by scanning the chunk buffer layers
 * in reverse. 26.1 reports the layer per quad, so the reduction is now explicit: the strictest layer
 * present wins. These assertions pin that ordering so a future reordering of
 * {@link ChunkSectionLayer} cannot quietly change which pass Create's spinning models land in.
 */
class BlockModelLayerTest {

	@Test
	void strictnessIsSolidThenCutoutThenTranslucent() {
		assertEquals(0, BlockModelLayers.strictness(ChunkSectionLayer.SOLID));
		assertEquals(1, BlockModelLayers.strictness(ChunkSectionLayer.CUTOUT));
		assertEquals(2, BlockModelLayers.strictness(ChunkSectionLayer.TRANSLUCENT));
	}

	@Test
	void strictestWinsInBothArgumentOrders() {
		for (ChunkSectionLayer a : ChunkSectionLayer.values())
			for (ChunkSectionLayer b : ChunkSectionLayer.values()) {
				ChunkSectionLayer expected =
					BlockModelLayers.strictness(a) >= BlockModelLayers.strictness(b) ? a : b;
				assertSame(expected, BlockModelLayers.strictest(a, b));
				assertSame(expected, BlockModelLayers.strictest(b, a),
					"reduction must not depend on the order quads are visited");
			}
	}

	@Test
	void reductionIsIdempotentAndAbsorbing() {
		for (ChunkSectionLayer layer : ChunkSectionLayer.values())
			assertSame(layer, BlockModelLayers.strictest(layer, layer));

		// A single translucent quad pulls the whole model into the translucent pass, which is the
		// behaviour the reversed chunk-layer scan had.
		assertSame(ChunkSectionLayer.TRANSLUCENT,
			BlockModelLayers.strictest(ChunkSectionLayer.SOLID, ChunkSectionLayer.TRANSLUCENT));
		// A cutout quad does not drag a translucent model back down.
		assertSame(ChunkSectionLayer.TRANSLUCENT,
			BlockModelLayers.strictest(ChunkSectionLayer.TRANSLUCENT, ChunkSectionLayer.CUTOUT));
		// An all-opaque model stays solid: this is the distinction Round 54's fallback could not make.
		assertSame(ChunkSectionLayer.SOLID,
			BlockModelLayers.strictest(ChunkSectionLayer.SOLID, ChunkSectionLayer.SOLID));
	}

	@Test
	void theVariantSeedIsTheHistoricalOne() {
		// Model variants are picked at random; a different seed can select a variant with a
		// different layer, so the seed is part of the contract, not an implementation detail.
		assertEquals(42L, BlockModelLayers.VARIANT_SEED);
	}

}
