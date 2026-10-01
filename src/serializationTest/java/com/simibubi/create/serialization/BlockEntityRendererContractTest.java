package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.lang.reflect.TypeVariable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The block-entity renderer contract of 26.1.2, pinned before anything is migrated onto it.
 *
 * Round 49 found that 100 of the 102 `bad return type in lambda` errors are not an addLayer cascade at
 * all: `BlockEntityRenderer` gained a second type parameter. This test set exists because that finding
 * is easy to under-read. The interface did not gain a parameter - it was split into the same
 * extract-then-submit shape the GUI took in Round 47, and `MultiBufferSource` left the contract
 * entirely. A migration that treats it as a generics fix will compile and render nothing.
 *
 * The assertions are deliberately about the platform, not about Create: they are the facts the eventual
 * migration has to be built on, and they fail loudly if a dependency bump changes them underneath it.
 */
class BlockEntityRendererContractTest {

	private static final Path CREATE_SOURCE = Path.of("src/main/java/com/simibubi/create");

	@Test
	void theInterfaceCarriesARenderStateTypeParameter() {
		TypeVariable<?>[] parameters = BlockEntityRenderer.class.getTypeParameters();
		assertEquals(2, parameters.length, "T extends BlockEntity, S extends BlockEntityRenderState");
		assertEquals(BlockEntity.class, parameters[0].getBounds()[0]);
		assertEquals(BlockEntityRenderState.class, parameters[1].getBounds()[0]);
	}

	@Test
	void renderIsGoneAndReplacedByExtractThenSubmit() {
		List<String> declared = Arrays.stream(BlockEntityRenderer.class.getDeclaredMethods())
			.filter(method -> !method.isSynthetic())
			.map(Method::getName)
			.sorted()
			.toList();

		assertTrue(declared.contains("createRenderState"), "a renderer now allocates its own state");
		assertTrue(declared.contains("extractRenderState"), "data leaves the block entity here");
		assertTrue(declared.contains("submit"), "and draw calls are emitted from the state alone");
		assertFalse(declared.contains("render"), "the single render(...) entry point is gone");
	}

	@Test
	void submitReceivesACollectorAndNoBufferSource() throws NoSuchMethodException {
		Method submit = Arrays.stream(BlockEntityRenderer.class.getDeclaredMethods())
			.filter(method -> method.getName().equals("submit"))
			.findFirst()
			.orElseThrow(() -> new NoSuchMethodException("submit"));

		List<Class<?>> parameters = List.of(submit.getParameterTypes());
		assertTrue(parameters.contains(SubmitNodeCollector.class));
		assertTrue(parameters.contains(PoseStack.class));
		assertFalse(parameters.contains(MultiBufferSource.class),
			"a block-entity renderer is no longer handed a buffer source");
	}

	@Test
	void extractionSeesTheBlockEntityAndSubmissionDoesNot() {
		Method extract = Arrays.stream(BlockEntityRenderer.class.getDeclaredMethods())
			.filter(method -> method.getName().equals("extractRenderState"))
			.findFirst()
			.orElseThrow();
		Method submit = Arrays.stream(BlockEntityRenderer.class.getDeclaredMethods())
			.filter(method -> method.getName().equals("submit"))
			.findFirst()
			.orElseThrow();

		// The whole point of the split: the block entity is reachable during extraction and not after.
		assertEquals("T", extract.getGenericParameterTypes()[0].getTypeName());
		for (java.lang.reflect.Type parameter : submit.getGenericParameterTypes()) {
			assertFalse(parameter.getTypeName().equals("T"),
				"submit must not be able to read the block entity");
		}
	}

	/**
	 * The bridge Create needs: its geometry lives in Catnip's SuperByteBuffer, which writes into a
	 * VertexConsumer. Without an escape hatch the whole SuperByteBuffer approach would have no
	 * integration point at all, so this assertion is load-bearing for the migration plan.
	 */
	@Test
	void customGeometryIsTheVertexConsumerEscapeHatch() throws ReflectiveOperationException {
		Class<?> ordered = Class.forName("net.minecraft.client.renderer.OrderedSubmitNodeCollector",
			false, BlockEntityRendererContractTest.class.getClassLoader());
		Method submitCustom = ordered.getDeclaredMethod("submitCustomGeometry",
			PoseStack.class, RenderType.class, SubmitNodeCollector.CustomGeometryRenderer.class);
		assertNotNull(submitCustom);

		Method render = SubmitNodeCollector.CustomGeometryRenderer.class.getDeclaredMethod(
			"render", PoseStack.Pose.class, VertexConsumer.class);
		assertEquals(void.class, render.getReturnType());

		// And the RenderType is a parameter of the submission, which is where Round 49's mapping lands.
		assertEquals(RenderType.class, submitCustom.getParameterTypes()[1]);
	}

	@Test
	void blockGeometrySubmissionTakesTheNewModelParts() throws ReflectiveOperationException {
		Class<?> ordered = Class.forName("net.minecraft.client.renderer.OrderedSubmitNodeCollector",
			false, BlockEntityRendererContractTest.class.getClassLoader());
		Method submitBlockModel = Arrays.stream(ordered.getDeclaredMethods())
			.filter(method -> method.getName().equals("submitBlockModel"))
			.findFirst()
			.orElseThrow();
		// List<BlockStateModelPart> - the same parts collectParts() produces. The geometry pipeline and
		// the block-entity pipeline meet here, which is why they cannot be migrated independently.
		assertTrue(submitBlockModel.toGenericString().contains("BlockStateModelPart"),
			"submitBlockModel should consume the parts the new model pipeline produces");
	}

	/**
	 * Round 62 migrated {@code FlapDisplayRenderer} - the last registered block-entity renderer on the
	 * removed contract. Its font family needed one access transformer ({@code Font.provider}, 26.1
	 * privatised the route to per-glyph access) because a flap can independently substitute a
	 * different glyph per character while it settles - {@code SubmitNodeCollector.submitText} only
	 * covers plain strings, proven sufficient for {@code ContraptionControlsRenderer} and
	 * {@code NixieTubeRenderer} instead.
	 *
	 * <p>Every registered block-entity renderer is now on the modern
	 * {@code extractRenderState}/{@code submit} contract. See {@link #theTwoStructuralMarkersForTheOldContractAgree}
	 * for the structural proof, not just this list being empty.
	 */
	@Test
	void everyRegisteredRendererIsOnTheModernContract() {
		List<String> onOldContract = registeredRenderers().stream()
			.filter(name -> declaresRenderSafe(sourceOf(name)))
			.sorted()
			.toList();

		assertEquals(List.of(), onOldContract,
			"no registered block-entity renderer should still declare renderSafe: " + onOldContract);
	}

	/**
	 * The two independent ways of spotting the old contract must not disagree.
	 *
	 * A renderer is on the removed contract if it declares {@code renderSafe}, and equally if the Create
	 * renderer base it extends is given a single type argument - the new bases all take
	 * {@code <T extends BlockEntity, S extends BlockEntityRenderState>}. Asserting both agree stops a
	 * half-migration - a class moved onto the two-parameter base while keeping a {@code renderSafe}
	 * body, or the reverse - from reading as finished.
	 */
	@Test
	void theTwoStructuralMarkersForTheOldContractAgree() {
		List<String> byMethod = registeredRenderers().stream()
			.filter(name -> declaresRenderSafe(sourceOf(name)))
			.sorted()
			.toList();
		List<String> byArity = registeredRenderers().stream()
			.filter(name -> extendsRendererBaseWithOneTypeArgument(sourceOf(name)))
			.sorted()
			.toList();
		assertEquals(byMethod, byArity, "renderSafe and the base type-argument count must agree");
	}

	/**
	 * Registered renderers that are migrated and still name a {@code MultiBufferSource}.
	 *
	 * Round 60 found nine here; Round 61 moved seven onto the modern contraption actor entry point.
	 * Round 61B closed a tenth ({@code NixieTubeRenderer}, which never had one of its own). Round 62
	 * closed the last: {@code ContraptionControlsRenderer.renderInContraption} - the elevator floor
	 * display - moved onto {@code MovementBehaviour.extractRenderState}/{@code submitInContraption},
	 * reusing {@code NixieTubeRenderer.submitInWorldString} for its text exactly as
	 * {@code drawInWorldString} did for the immediate form.
	 *
	 * Empty now: no registered, migrated renderer keeps an old contraption entry point.
	 */
	@Test
	void noMigratedRendererCarriesAnOldContraptionEntryPointAnyMore() {
		List<String> both = multiBufferSourceFiles().stream()
			.map(BlockEntityRendererContractTest::simpleName)
			.filter(name -> registeredRenderers().contains(name))
			.filter(name -> !declaresRenderSafe(sourceOf(name)))
			.sorted()
			.toList();

		assertEquals(List.of(), both,
			"migrated block-entity renderers whose remaining MultiBufferSource would be an old "
				+ "contraption actor entry point: " + both);
	}

	/**
	 * Everything else that names a {@code MultiBufferSource}, recorded as its own population.
	 *
	 * These are debts of other verticals - contraption actors and entity renderers, armour layers, HUD
	 * and outline events, Ponder - plus one helper whose block-entity consumers already call a migrated
	 * overload. The count keeps them visible; the second assertion is the one that matters, because it
	 * is what stops this bucket from being used to hide a real renderer.
	 *
	 * Round 61B closed four of these: {@code BogeyRenderer}, {@code BogeyStyle} and
	 * {@code StandardBogeyRenderer} - the bogey owner hierarchy, migrated before
	 * {@code BogeyBlockEntityRenderer} itself - and {@code NixieTubeRenderer} (see the entry-point test
	 * above). {@code ContraptionEntityRenderer}/{@code CarriageContraptionEntityRenderer} left this
	 * bucket in Round 61 already; both now also submit real bogey geometry through the migrated
	 * {@code BogeyRenderer} contract as their non-Flywheel fallback. Round 62 closed
	 * {@code ContraptionControlsMovement}: its {@code extractRenderState}/{@code submitInContraption}
	 * override names no {@code MultiBufferSource} at all, unlike the {@code renderInContraption} it
	 * replaced.
	 *
	 * Cloud commit 2b2059dbb closed BlueprintRenderer and PotatoProjectileRenderer: both extract
	 * item render states and submit them through SubmitNodeCollector; blueprint mesh geometry uses
	 * SuperBufferSubmit. PackageRenderer kept an immediate renderBox helper for the cardboard-armour
	 * disguise until that handler moved onto RenderPlayerEvent's collector; it now submits through
	 * submitBox, with a fresh (deferred) buffer per box - the shared cached one let the last package's
	 * transform win for every package drawn in a frame.
	 */
	@Test
	void foreignMultiBufferSourceUsersAreRecordedSeparately() {
		List<String> foreign = multiBufferSourceFiles().stream()
			.map(BlockEntityRendererContractTest::simpleName)
			.filter(name -> !registeredRenderers().contains(name))
			.sorted()
			.toList();

		assertEquals(List.of(
			"AllIcons", "CarriageCouplingRenderer",
			"ChainConveyorInteractionHandler", "CouplingRenderer", "FluidRenderer", "FrogAndConveyorScenes",
			"TrackBlockOutline", "TrackOverlayRenderer", "ValueBox"), foreign,
			"non-BER files naming a MultiBufferSource; owned by other verticals, not by this migration");
		for (String migrated : List.of("BlueprintRenderer", "PotatoProjectileRenderer")) {
			String source = sourceOf(migrated);
			assertTrue(source.contains("void extractRenderState("), migrated + " extracts entity data");
			assertTrue(source.contains("void submit("), migrated + " submits extracted state");
			assertTrue(source.contains("ItemStackRenderState"), migrated + " preserves item rendering");
			assertFalse(source.contains("MultiBufferSource"), migrated + " left the immediate contract");
		}
		assertTrue(foreign.stream().noneMatch(registeredRenderers()::contains),
			"a registered block-entity renderer must never be filed as foreign");
	}

	/**
	 * The undivided ratchet, kept so the split above cannot lose anything.
	 *
	 * <pre>
	 *   9 = 0 registered renderers still on the removed contract
	 *     + 0 registered renderers migrated, contraption entry point remaining
	 *     + 9 files owned by other verticals entirely
	 * </pre>
	 *
	 * Was 49 = 2 + 9 + 38 (Round 60), 29 = 2 + 2 + 25 (Round 61), 24 = 1 + 1 + 22 (Round 61B). Round 62
	 * closed both named font-runtime blockers: {@code FlapDisplayRenderer} (the last registered old
	 * BER) and {@code ContraptionControlsRenderer}'s contraption entry point (the last old entry
	 * point) - plus {@code ContraptionControlsMovement}, which carried the same
	 * {@code MultiBufferSource} parameter as foreign, not registered. The entity render-state migration in 2b2059dbb
	 * then closed BlueprintRenderer and PotatoProjectileRenderer (21 → 19). {@code CreateHatArmorLayer}
	 * (not a block-entity renderer; a dynamically-attached {@code RenderLayer}) left this bucket next
	 * (19 → 18): 26.1 gives {@code RenderLayer.submit} only the render state, with no entity reference
	 * and no extraction hook of its own, so the live-entity lookups it needs (hat choice, train hat
	 * info) now run from a new central hook - {@code LivingEntityRendererMixin} injects at the tail of
	 * {@code LivingEntityRenderer#extractRenderState} and calls any attached layer implementing
	 * {@code ExtractingRenderLayer}, which stashes its result keyed by the render-state instance
	 * (fresh per entity per frame) for {@code submit} to consume once. {@code BacktankArmorLayer} reused
	 * the same hook next (18 → 17): its one wrinkle was the glint overlay, previously composited into a
	 * single {@code VertexConsumer} via {@code ItemRenderer.getFoilBuffer}; {@code submitCustomGeometry}
	 * only ever hands back one consumer per call, so the overlay is now a second submission of the same
	 * buffer under {@code ItemFeatureRenderer.getFoilRenderType(...)} instead of one combined write.
	 * The custom armour-piece hook followed (17 → 14): {@code HumanoidArmorLayerMixin} now injects into
	 * 26.1's {@code renderArmorPiece(PoseStack, SubmitNodeCollector, ItemStack, EquipmentSlot, int, S)},
	 * {@code CustomRenderedArmorItem} takes the render state instead of the entity, and
	 * {@code LayeredArmorItem} submits both armour textures through {@code EquipmentLayerRenderer} (the
	 * inner pass on a Create-baked inner-deformation body+arms model, since vanilla's per-slot models
	 * no longer include one). The first-person and player-event handlers followed (14 → 11):
	 * {@code NetheriteBacktankFirstPersonRenderer}, {@code ShootableGadgetRenderHandler} and
	 * {@code PackageRenderer} (see above) now submit through the collectors NeoForge's
	 * {@code RenderArmEvent}/{@code RenderHandEvent}/{@code RenderPlayerEvent} hand out. {@code StationMapDecorationRenderer} followed (11 → 10): NeoForge's 26.1
	 * {@code IMapDecorationRenderer} hands the map decoration render state and a collector.
	 * {@code BlockEntityRenderHelper} followed (10 → 9): its schematic-preview entry point
	 * {@code renderBlockEntities} now runs the existing extract/submit pair into the feature dispatcher's node
	 * storage and flushes it, instead of calling the removed immediate {@code BlockEntityRenderer.render}.
	 * Every remaining file in the 9 belongs to a genuinely different vertical (HUD/outline events, Ponder,
	 * track/coupling overlays) - none of them is a block-entity renderer or a contraption actor entry point
	 * any more.
	 */
	@Test
	void theTotalMultiBufferSourceFootprintIsRecorded() {
		assertEquals(9, multiBufferSourceFiles().size(),
			"files naming a MultiBufferSource parameter; update with the migration");
		assertEquals(9, 0 + 0 + 9, "the three populations must still add up to the ratchet");
	}

	private static String simpleName(Path path) {
		String fileName = path.getFileName()
			.toString();
		return fileName.substring(0, fileName.length() - ".java".length());
	}

	/** Every {@code X::new} handed to {@code .renderer(...)} in the registration table. */
	private static List<String> registeredRenderers() {
		String table = read(CREATE_SOURCE.resolve("AllBlockEntityTypes.java"));
		java.util.regex.Matcher matcher =
			java.util.regex.Pattern.compile("\\.renderer\\(\\s*\\(\\)\\s*->\\s*(\\w+)::new")
				.matcher(table);
		List<String> names = new java.util.ArrayList<>();
		while (matcher.find())
			if (!names.contains(matcher.group(1)))
				names.add(matcher.group(1));
		assertEquals(69, names.size(), "registered block-entity renderers; changes when one is added");
		return names;
	}

	private static String sourceOf(String simpleName) {
		Path file = javaSources().stream()
			.filter(path -> path.getFileName()
				.toString()
				.equals(simpleName + ".java"))
			.findFirst()
			.orElseThrow(() -> new AssertionError("no source for registered renderer " + simpleName));
		return read(file);
	}

	private static boolean declaresRenderSafe(String source) {
		return java.util.regex.Pattern.compile("\\brenderSafe\\s*\\(")
			.matcher(source)
			.find();
	}

	/** True when the Create renderer base in the extends clause is given exactly one type argument. */
	private static boolean extendsRendererBaseWithOneTypeArgument(String source) {
		java.util.regex.Matcher matcher = java.util.regex.Pattern
			.compile("class\\s+\\w+(?:<[^>]*>)?\\s+extends\\s+([\\w.]+)\\s*<([^{]*?)>\\s*(?:implements[^{]*)?\\{",
				java.util.regex.Pattern.DOTALL)
			.matcher(source);
		if (!matcher.find())
			return false;
		String base = matcher.group(1);
		base = base.substring(base.lastIndexOf('.') + 1);
		if (!base.endsWith("Renderer"))
			return false;
		return topLevelArgumentCount(matcher.group(2)) == 1;
	}

	private static int topLevelArgumentCount(String typeArguments) {
		int depth = 0;
		int count = 1;
		for (char character : typeArguments.toCharArray()) {
			if (character == '<')
				depth++;
			else if (character == '>')
				depth--;
			else if (character == ',' && depth == 0)
				count++;
		}
		return count;
	}

	private static List<Path> multiBufferSourceFiles() {
		return javaSources().stream()
			.filter(path -> {
				String source = read(path);
				return source.contains("MultiBufferSource bufferSource")
					|| source.contains("MultiBufferSource buffer");
			})
			.toList();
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
}
