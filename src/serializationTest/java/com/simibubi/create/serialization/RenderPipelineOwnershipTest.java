package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;

import net.minecraft.client.renderer.RenderPipelines;

/**
 * Round 59: what a render type is made of now, and what it can no longer be made of.
 *
 * <p>Create used to describe a pass as a stack of mutable shards - a transparency shard, a shader
 * shard, a cull shard - assembled into {@code RenderType.CompositeState}. 26.1 split that in two: the
 * GPU state is frozen into a {@link RenderPipeline} registered up front, and only the per-draw
 * settings (texture, lightmap, sorting) stay with the render type. A port that missed the split would
 * still compile if someone wrote a shard-shaped helper, so these tests pin the pieces Create's own
 * pipelines were derived from, and assert the absences that make a fake unnecessary.
 */
class RenderPipelineOwnershipTest {

	private static final Path CREATE_SOURCE = Path.of("src/main/java/com/simibubi/create");
	private static final Path CREATE_RESOURCES = Path.of("src/main/resources/assets/create");

	/**
	 * The reason {@code RenderTypes.entityCutoutBlockMipped()} is built on ENTITY_CUTOUT_CULL and not
	 * on the similarly named ENTITY_CUTOUT: the two differ in GPU state, not just in name. Choosing by
	 * name similarity would silently turn culling off for every Create item drawn in that pass.
	 */
	@Test
	void entityCutoutAndEntityCutoutCullAreNotInterchangeable() {
		assertTrue(RenderPipelines.ENTITY_CUTOUT_CULL.isCull(), "ENTITY_CUTOUT_CULL culls");
		assertFalse(RenderPipelines.ENTITY_CUTOUT.isCull(), "ENTITY_CUTOUT does not");
		assertNotEquals(RenderPipelines.ENTITY_CUTOUT.getShaderDefines(),
			RenderPipelines.ENTITY_CUTOUT_CULL.getShaderDefines(),
			"and they do not even compile the same shader");
	}

	/** An opaque pipeline states "no blending" explicitly; it is not the absence of a decision. */
	@Test
	void defaultColorTargetStateIsOpaqueAndWritesEverything() {
		assertTrue(ColorTargetState.DEFAULT.blendFunction()
			.isEmpty());
		assertEquals(ColorTargetState.WRITE_ALL, ColorTargetState.DEFAULT.writeMask());
		assertTrue(ColorTargetState.DEFAULT.writeAlpha(), "including the alpha channel");
	}

	/** Additive and translucent are different blend functions, so they are different pipelines. */
	@Test
	void additiveIsNotTranslucent() {
		assertNotEquals(BlendFunction.ADDITIVE, BlendFunction.TRANSLUCENT);
		assertTrue(new ColorTargetState(BlendFunction.ADDITIVE).blendFunction()
			.isPresent());
	}

	/**
	 * The two defines Create's glowing pass is built from exist as vanilla shader defines. The old
	 * {@code create:glowing_shader} was the vanilla entity shader minus the overlay mix and minus
	 * cardinal lighting, which is exactly these two - so the mod's own GLSL had nothing left to say.
	 */
	@Test
	void theGlowingPassIsTwoVanillaDefines() {
		assertFalse(definesOf(RenderPipelines.ENTITY_TRANSLUCENT).contains("NO_OVERLAY"),
			"the plain entity pass keeps its overlay");

		RenderPipeline glowing = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
			.withLocation("test/glowing")
			.withShaderDefine("NO_OVERLAY")
			.withShaderDefine("NO_CARDINAL_LIGHTING")
			.build();

		assertTrue(definesOf(glowing).contains("NO_OVERLAY"));
		assertTrue(definesOf(glowing).contains("NO_CARDINAL_LIGHTING"));
		assertFalse(definesOf(glowing).contains("EMISSIVE"),
			"glowing is unshaded, not fullbright - the lightmap still applies");
	}

	/** A valueless {@code withShaderDefine} lands in the flag set, not the key/value map. */
	private static Set<String> definesOf(RenderPipeline pipeline) {
		return pipeline.getShaderDefines()
			.flags();
	}

	/** The mod-owned shader the glowing pass used to need is gone, not merely unreferenced. */
	@Test
	void theModOwnedGlowingShaderIsDeleted() {
		for (String extension : List.of("json", "vsh", "fsh"))
			assertFalse(Files.exists(CREATE_RESOURCES.resolve("shaders/core/glowing_shader." + extension)),
				"glowing_shader." + extension + " should have been removed");
	}

	/**
	 * The hooks a code-drawn item used to hang from. Both are gone in 26.1, and the only way to keep
	 * the old shape compiling would be to invent them - so no Create source may name them.
	 */
	@Test
	void theRemovedCustomItemRendererHooksAreNotReintroduced() {
		for (String banned : List.of("getCustomRenderer", "BlockEntityWithoutLevelRenderer",
			"SimpleCustomRenderer", "isCustomRenderer")) {
			List<Path> offenders = javaSources().filter(path -> code(path).contains(banned))
				.toList();
			assertTrue(offenders.isEmpty(), banned + " is gone from 26.1; still named in " + offenders);
		}
	}

	/** Items no longer carry a client hook, so nothing may override the one that was removed. */
	@Test
	void noItemStillOverridesInitializeClientForRendering() {
		List<Path> offenders = javaSources()
			.filter(path -> read(path).contains("initializeClient(Consumer<IClientItemExtensions>"))
			.toList();
		assertTrue(offenders.isEmpty(), "IItemExtension#initializeClient was removed; still overridden in " + offenders);
	}

	private static Stream<Path> javaSources() {
		try {
			return Files.walk(CREATE_SOURCE)
				.filter(path -> path.toString()
					.endsWith(".java"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String read(Path path) {
		try {
			return Files.readString(path);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * The file with its comments removed.
	 *
	 * <p>Naming a removed hook is the point of several of this round's doc comments - they explain
	 * what a class used to hang from and why it no longer does. Only the code must be free of it.
	 */
	private static String code(Path path) {
		return read(path).replaceAll("(?s)/\\*.*?\\*/", "")
			.replaceAll("(?m)//.*$", "");
	}

}
