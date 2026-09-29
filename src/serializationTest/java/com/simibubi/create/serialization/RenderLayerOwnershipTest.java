package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.platform.Transparency;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

/**
 * Round 49: where the old render-layer declaration went, held in place by the platform's own types.
 *
 * Create used to say `addLayer(() -> RenderType::cutoutMipped)` next to a block. In 26.1.2 that sentence
 * has no subject: `RenderType` has no such factory, `ChunkSectionLayer` has no CUTOUT_MIPPED, and
 * Registrate has no `addLayer`. The decision moved, and it moved in two different directions at once -
 * the alpha half to the texture's own pixels, the mipmap half to texture metadata.
 *
 * These tests pin that chain. They deliberately assert absences too: the fastest way to "fix" 115
 * compiler errors would be a `cutoutMipped()` alias, and the point is that such an alias would return
 * a value the platform no longer consults.
 */
class RenderLayerOwnershipTest {

	private static final Path CREATE_SOURCE = Path.of("src/main/java/com/simibubi/create");

	// ─── the alpha half: the texture's own pixels decide ───

	@Test
	void transparencyIsATwoBitFactAboutPixels() {
		assertTrue(Transparency.NONE.isOpaque());
		assertFalse(Transparency.TRANSPARENT.isOpaque());
		assertFalse(Transparency.TRANSLUCENT.isOpaque());
		assertEquals(Transparency.TRANSPARENT_AND_TRANSLUCENT, Transparency.of(true, true));
		// Merging faces widens transparency, never narrows it.
		assertEquals(Transparency.TRANSPARENT_AND_TRANSLUCENT,
			Transparency.TRANSPARENT.or(Transparency.TRANSLUCENT));
		assertEquals(Transparency.TRANSPARENT, Transparency.TRANSPARENT.or(Transparency.NONE));
	}

	@Test
	void chunkSectionLayerHasThreeValuesAndNoMippedVariant() {
		// Read the constants without initialising the enum: its constructor pulls in RenderPipelines.
		List<String> constants = enumConstantNames("net.minecraft.client.renderer.chunk.ChunkSectionLayer");
		assertEquals(List.of("SOLID", "CUTOUT", "TRANSLUCENT"), constants);
		assertFalse(constants.contains("CUTOUT_MIPPED"),
			"CUTOUT_MIPPED is gone; mipmapping is no longer a chunk layer");
	}

	@Test
	void theLayerIsDerivedFromTransparency() throws ReflectiveOperationException {
		Class<?> layer = Class.forName("net.minecraft.client.renderer.chunk.ChunkSectionLayer");
		Method byTransparency = layer.getDeclaredMethod("byTransparency", Transparency.class);
		assertTrue(Modifier.isStatic(byTransparency.getModifiers()));
		assertEquals(layer, byTransparency.getReturnType(),
			"the layer is a function of transparency, not of a registration call");
		// There is no overload taking a Block, a BlockState or a RenderType: nothing registers a layer.
		for (Method method : layer.getDeclaredMethods()) {
			for (Class<?> parameter : method.getParameterTypes()) {
				assertFalse(parameter.getName().endsWith(".Block"), "a block cannot select its own layer");
				assertFalse(parameter.equals(RenderType.class), "a RenderType cannot select a chunk layer");
			}
		}
	}

	@Test
	void aModelCanOverrideTranslucencyButNothingElse() {
		// A bare string is the ordinary case: the sprite decides.
		Material plain = Material.CODEC
			.parse(JsonOps.INSTANCE, JsonParser.parseString("\"create:block/shaft\""))
			.getOrThrow();
		assertEquals(Identifier.parse("create:block/shaft"), plain.sprite());
		assertFalse(plain.forceTranslucent());

		// The only escape hatch: an opaque texture that must still render translucent.
		Material forced = Material.CODEC
			.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"sprite\":\"create:block/tiled_glass\",\"force_translucent\":true}"))
			.getOrThrow();
		assertTrue(forced.forceTranslucent());

		// There is no "force_cutout" and no "force_solid": those are pixel facts, not declarations.
		assertFalse(Material.CODEC
			.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"sprite\":\"create:block/x\",\"force_cutout\":true}"))
			.result()
			.map(Material::forceTranslucent)
			.orElse(false));
	}

	// ─── the mipmap half: texture metadata decides ───

	@Test
	void mipmapIsATextureMetadataStrategy() {
		List<String> strategies = Stream.of(MipmapStrategy.values())
			.map(Enum::name)
			.toList();
		assertEquals(List.of("AUTO", "MEAN", "CUTOUT", "STRICT_CUTOUT", "DARK_CUTOUT"), strategies);
		assertEquals("auto", MipmapStrategy.AUTO.getSerializedName());
	}

	@Test
	void mipmapStrategyDefaultsToAutoInTextureMetadata() {
		TextureMetadataSection section = TextureMetadataSection.CODEC
			.parse(JsonOps.INSTANCE, JsonParser.parseString("{}"))
			.getOrThrow();
		// AUTO is what makes the old cutoutMipped behaviour the default: MipmapGenerator picks CUTOUT
		// for a sprite that has transparency and MEAN for one that does not.
		assertEquals(MipmapStrategy.AUTO, section.mipmapStrategy());
		assertEquals(0.0F, section.alphaCutoffBias());
		assertFalse(section.blur());
		assertFalse(section.clamp());

		TextureMetadataSection explicit = TextureMetadataSection.CODEC
			.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"mipmap_strategy\":\"strict_cutout\"}"))
			.getOrThrow();
		assertEquals(MipmapStrategy.STRICT_CUTOUT, explicit.mipmapStrategy());
	}

	// ─── the absences ───

	@Test
	void renderTypeHasNoNamedLayerFactoriesLeft() {
		List<String> factories = new ArrayList<>();
		for (Method method : RenderType.class.getDeclaredMethods()) {
			if (method.isSynthetic()) {
				continue;
			}
			if (Modifier.isStatic(method.getModifiers()) && method.getReturnType().equals(RenderType.class)) {
				factories.add(method.getName());
			}
		}
		assertEquals(List.of("create"), factories,
			"the only way to obtain a RenderType is to describe one; the named layers are gone");
		for (String gone : List.of("solid", "cutout", "cutoutMipped", "translucent")) {
			assertFalse(factories.contains(gone), "RenderType." + gone + " should not exist");
		}
	}

	@Test
	void createDoesNotReintroduceARenderLayerAlias() {
		// The cheapest way to silence this family would be a Create-side cutoutMipped(). It would compile
		// and it would be a lie: nothing in the pipeline reads a RenderType to choose a chunk layer.
		for (Path path : javaSources()) {
			String source = read(path);
			assertFalse(source.contains("RenderType cutoutMipped("),
				path + " declares a cutoutMipped factory; the concept no longer exists");
			assertFalse(source.contains("ChunkSectionLayer.CUTOUT_MIPPED"),
				path + " names a ChunkSectionLayer value that does not exist");
			assertFalse(source.contains("cutoutMippedAlias") || source.contains("legacyCutoutMipped"),
				path + " reintroduces the removed layer under another name");
		}
	}

	@Test
	void createNoLongerDeclaresAutomaticRenderLayers() {
		// cutout / cutoutMipped / solid are derived from the sprite now, so declaring them is dead code.
		List<String> offenders = new ArrayList<>();
		for (Path path : javaSources()) {
			String source = read(path);
			for (String automatic : List.of("RenderType::cutoutMipped", "RenderType::cutout", "RenderType::solid")) {
				if (source.contains(".addLayer(() -> " + automatic + ")")) {
					offenders.add(CREATE_SOURCE.relativize(path) + " → " + automatic);
				}
			}
		}
		assertEquals(List.of(), offenders,
			"these layers are now a property of the texture; declaring them registers nothing");
	}

	@Test
	void translucentDeclarationsAreStillOpenAndCounted() {
		// Deliberately NOT migrated: an opaque texture rendered translucent cannot be derived from pixels,
		// it needs force_translucent in the model. Removing the call would silently change how it renders.
		// Since the Registrate 26.1 migration the five declarations are recorded, not called: addLayer no
		// longer exists, so each became DeclaredRenderLayers.translucent(), which keeps the block on record
		// until the model work that consumes it (force_translucent) lands.
		int translucent = 0;
		for (Path path : javaSources()) {
			String source = read(path);
			int index = 0;
			while ((index = source.indexOf(".transform(DeclaredRenderLayers.translucent())", index)) >= 0) {
				translucent++;
				index++;
			}
			if (source.contains(".addLayer(() -> RenderType::translucent)"))
				translucent += 1000; // the old call must not come back: it no longer compiles or registers
		}
		assertEquals(5, translucent,
			"the translucent declarations are the open half of this migration; update this count with the work");
	}

	private static List<String> enumConstantNames(String className) {
		try {
			Class<?> type = Class.forName(className, false, RenderLayerOwnershipTest.class.getClassLoader());
			List<String> names = new ArrayList<>();
			for (Field field : type.getDeclaredFields()) {
				if (field.isEnumConstant()) {
					names.add(field.getName());
				}
			}
			assertNotNull(names);
			return names;
		} catch (ClassNotFoundException failure) {
			throw new AssertionError("missing platform type: " + className, failure);
		}
	}

	private static List<Path> javaSources() {
		try (Stream<Path> files = Files.walk(CREATE_SOURCE)) {
			return files.filter(path -> path.toString().endsWith(".java")).toList();
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static String read(Path path) {
		try {
			return Files.readString(path);
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	// ─── block-entity rendering: a separate concern from chunk layers ───

	/**
	 * The mapping Create now uses, taken from vanilla's own BlockFeatureRenderer (lines 110-115), which
	 * renders block quads into a MultiBufferSource exactly as Create's block-entity renderers do.
	 * Name similarity was not the evidence; that switch statement was.
	 */
	private static final List<String> MOVING_BLOCK_TYPES =
		List.of("solidMovingBlock", "cutoutMovingBlock", "translucentMovingBlock");

	@Test
	void theMovingBlockRenderTypesExistAndCoverEveryChunkLayer() throws ReflectiveOperationException {
		Class<?> renderTypes = Class.forName(
			"net.minecraft.client.renderer.rendertype.RenderTypes", false,
			RenderLayerOwnershipTest.class.getClassLoader());
		for (String name : MOVING_BLOCK_TYPES) {
			Method method = renderTypes.getDeclaredMethod(name);
			assertTrue(Modifier.isStatic(method.getModifiers()));
			assertEquals(RenderType.class, method.getReturnType());
		}
		// One per chunk layer, no more and no less: a mipped variant would have nothing to map from.
		assertEquals(enumConstantNames("net.minecraft.client.renderer.chunk.ChunkSectionLayer").size(),
			MOVING_BLOCK_TYPES.size());
	}

	@Test
	void noBlockEntityRendererStillAsksRenderTypeForALayer() {
		List<String> offenders = new ArrayList<>();
		for (Path path : javaSources()) {
			String source = read(path);
			if (source.contains("GuiGraphics")) {
				continue; // the GUI render-state family, migrated on its own terms
			}
			for (String gone : List.of("RenderType.solid()", "RenderType.cutout()",
				"RenderType.cutoutMipped()", "RenderType.translucent()")) {
				if (source.contains(gone)) {
					offenders.add(CREATE_SOURCE.relativize(path) + " → " + gone);
				}
			}
		}
		assertEquals(List.of(), offenders, "these factories no longer exist on RenderType");
	}

	@Test
	void cutoutDoesNotSilentlyBecomeSolid() {
		// The negative this migration most needs: a cutout surface drawn through the solid pipeline
		// loses its alpha test and renders its transparent pixels black.
		for (Path path : javaSources()) {
			String source = read(path);
			assertFalse(source.contains("cutoutMipped()) -> RenderTypes.solidMovingBlock")
				|| source.contains("/* cutout */ RenderTypes.solidMovingBlock"),
				path + " maps a cutout intent onto the solid render type");
		}
	}

	@Test
	void theDatagenPathForTranslucencyExists() throws ReflectiveOperationException {
		// The open half of the migration has a named destination: the five remaining declarations become
		// force_translucent in the model, and vanilla datagen expresses that here. Asserting it now means
		// the eventual work has a target that is known to exist rather than one that sounds plausible.
		Class<?> textureMapping = Class.forName("net.minecraft.client.data.models.model.TextureMapping",
			false, RenderLayerOwnershipTest.class.getClassLoader());
		Method forceAllTranslucent = textureMapping.getDeclaredMethod("forceAllTranslucent");
		assertEquals(textureMapping, forceAllTranslucent.getReturnType());

		Method withForceTranslucent = Material.class.getDeclaredMethod("withForceTranslucent", boolean.class);
		assertEquals(Material.class, withForceTranslucent.getReturnType());
	}
}
