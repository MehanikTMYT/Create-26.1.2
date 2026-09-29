package com.simibubi.create.foundation.block;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.nullness.NonNullFunction;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * What became of {@code addLayer(() -> RenderType::...)} (see Round 49's {@code RenderLayerOwnershipTest}).
 *
 * <p>PORT(26.1): Registrate's {@code addLayer} and the named {@code RenderType} layer factories are gone. A quad's
 * chunk layer now follows its sprite's transparency, so the <em>cutout</em> declarations carry no information any
 * more and {@link Layer#CUTOUT}/{@link Layer#CUTOUT_MIPPED} are no-ops. <em>Translucent</em> is different: an opaque texture that 1.21.1
 * rendered translucent cannot be derived from pixels and needs {@code force_translucent} on its model material.
 * Those declarations are therefore not dropped - they are recorded here, per block, as the open half of the
 * migration, until the model work that consumes them exists.
 */
public final class DeclaredRenderLayers {

	public enum Layer {
		/** Formerly {@code RenderType::cutout}: now derived from the texture; declares nothing. */
		CUTOUT,
		/** Formerly {@code RenderType::cutoutMipped}: now derived from the texture (mipmapping from metadata). */
		CUTOUT_MIPPED,
		/** Formerly {@code RenderType::translucent}: recorded, see {@link #translucentBlocks()}. */
		TRANSLUCENT
	}

	private static final Set<Identifier> TRANSLUCENT = ConcurrentHashMap.newKeySet();

	private DeclaredRenderLayers() {
	}

	/** Replacement for the 1.21.1 translucent {@code addLayer} declaration. */
	public static <T extends Block, P> NonNullFunction<BlockBuilder<T, P>, BlockBuilder<T, P>> translucent() {
		return builder -> builder.onRegister(block -> TRANSLUCENT.add(BuiltInRegistries.BLOCK.getKey(block)));
	}

	/** Replacement for {@code .addLayer(layerSupplier)} where the layer was a parameter. */
	public static <T extends Block, P> NonNullFunction<BlockBuilder<T, P>, BlockBuilder<T, P>> of(Layer layer) {
		return layer == Layer.TRANSLUCENT ? translucent() : builder -> builder;
	}

	/** Blocks that 1.21.1 rendered in the translucent layer by declaration. */
	public static Set<Identifier> translucentBlocks() {
		return Collections.unmodifiableSet(TRANSLUCENT);
	}
}
