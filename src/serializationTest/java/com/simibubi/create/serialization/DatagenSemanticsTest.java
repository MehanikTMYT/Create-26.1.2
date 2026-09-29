package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.foundation.data.CreateBlockStateModels;
import com.simibubi.create.foundation.data.CreateOrientation;
import com.simibubi.create.serialization.GeneratedResourceSemantics.Verdict;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.PropertyValueList;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Does Create's datagen still mean the same thing on 26.1.2?
 *
 * <p>The Registrate migration replaces the entire vocabulary Create's blockstate generation was written in:
 * the model-file handle, the integer rotations and the variant builder are gone, and {@code MultiVariant},
 * {@code VariantMutator} and {@code Quadrant} take their place. Nothing about that change is checkable by the
 * compiler - a model at the wrong angle, or a variant that quietly disappeared, compiles perfectly.
 *
 * <p>So the check is the output. These tests build variants with the new API and the migrated rotation tables,
 * encode them through Minecraft's own codec, and compare the result against the resources Create's <em>old</em>
 * generators produced, frozen before the migration began.
 *
 * <p><b>What is and is not covered.</b> Minecraft's registries cannot be bootstrapped in this source set - the
 * game's {@code SharedConstants} demands an FML loader - so a real {@code Block} cannot be constructed and
 * {@code MultiVariantGenerator} cannot be driven end to end here. What is driven end to end is everything Create
 * owns: the rotation tables, the quadrant conversion, the variant construction and the codec output. The step
 * that is skipped is vanilla's own dispatch plumbing, and that is not what this migration can get wrong.
 */
class DatagenSemanticsTest {

    private static final String CREATE = "create";

    private static String golden(String path) {
        try (InputStream stream = DatagenSemanticsTest.class.getResourceAsStream("/golden/" + path)) {
            assertNotNull(stream, "missing golden fixture: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new AssertionError("golden fixture unreadable: " + path, failure);
        }
    }

    /**
     * Encodes a variant map the way the generated file reads it.
     * <p>
     * The per-variant JSON - model, {@code x}, {@code y}, {@code uvlock} - comes from Minecraft's own
     * {@link Variant#CODEC}, which is the part a migration can get wrong. Only the surrounding
     * {@code {"variants": ...}} envelope is assembled here, because the codec that would produce it
     * ({@code BlockStateModelDispatcher.CODEC}) is NeoForge-extended and needs a running game to resolve its
     * custom-model dispatch. Using the vanilla variant codec keeps the comparison against real encoder output.
     */
    private static String encode(Map<String, MultiVariant> variants) {
        JsonObject variantsJson = new JsonObject();
        variants.forEach((key, variant) -> {
            var entries = variant.variants().unwrap();
            assertEquals(1, entries.size(), "Create emits exactly one variant per state");
            JsonElement encoded = Variant.CODEC.encodeStart(JsonOps.INSTANCE, entries.getFirst().value())
                    .getOrThrow(message -> new AssertionError("could not encode variant: " + message));
            variantsJson.add(key, encoded);
        });
        JsonObject root = new JsonObject();
        root.add("variants", variantsJson);
        return new GsonBuilder().create().toJson(root);
    }

    // Properties built here rather than taken from BlockStateProperties: that class initialises the whole sound
    // registry, which needs a running game. These carry the same names, and the name is all a variant key uses.
    private static final EnumProperty<Axis> AXIS = EnumProperty.create("axis", Axis.class);
    private static final EnumProperty<Direction> FACING = EnumProperty.create("facing", Direction.class);
    private static final EnumProperty<Direction> HORIZONTAL_FACING =
            EnumProperty.create("facing", Direction.class, Direction.Plane.HORIZONTAL);
    private static final BooleanProperty AXIS_ALONG_FIRST = BooleanProperty.create("axis_along_first");

    private static <T extends Comparable<T>> String key(Property<T> property, T value) {
        return PropertyValueList.of(property.value(value)).getKey();
    }

    // ---- the shapes Create actually generates ------------------------------------------------------------------

    @Test
    void aSimpleBlockStillProducesOneUnconditionalVariant() {
        MultiVariant model = CreateBlockStateModels.standardModel(CREATE, "andesite_casing");
        String generated = encode(Map.of(PropertyValueList.EMPTY.getKey(), model));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/simple_cube.json"), generated, java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    @Test
    void anAxisBlockStillTurnsExactlyAsItDidBefore() {
        MultiVariant model = CreateBlockStateModels.standardModel(CREATE, "shaft");
        Map<String, MultiVariant> variants = new LinkedHashMap<>();
        for (Axis axis : new Axis[] { Axis.X, Axis.Y, Axis.Z }) {
            variants.put(key(AXIS, axis),
                    model.with(CreateBlockStateModels.rotate(CreateOrientation.forAxis(axis))));
        }

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/axis_block.json"), encode(variants), java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    @Test
    void aHorizontalBlockStillFacesTheSameWay() {
        MultiVariant model = CreateBlockStateModels.partialModel(CREATE, "mechanical_press", "block");
        Map<String, MultiVariant> variants = new LinkedHashMap<>();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            variants.put(key(HORIZONTAL_FACING, facing),
                    model.with(CreateBlockStateModels.rotate(CreateOrientation.forHorizontalFacing(facing))));
        }

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/horizontal_directional.json"), encode(variants), java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    /**
     * The hardest shape Create has: a facing/axis pair that selects both the model and the rotation, across a
     * twelve-state matrix. If any of that arithmetic drifted, this is where it shows.
     */
    @Test
    void theDirectionalAxisMatrixStillSelectsTheSameModelsAndAngles() {
        Map<String, MultiVariant> variants = new LinkedHashMap<>();
        for (Direction facing : Direction.values()) {
            for (boolean alongFirst : new boolean[] { false, true }) {
                boolean vertical = CreateOrientation.directionalAxisUsesVerticalModel(facing, alongFirst);
                MultiVariant model = CreateBlockStateModels.partialModel(CREATE, "deployer",
                        vertical ? "vertical" : "horizontal");
                String variantKey = PropertyValueList.of(AXIS_ALONG_FIRST.value(alongFirst))
                        .extend(FACING.value(facing))
                        .getKey();
                variants.put(variantKey, model.with(CreateBlockStateModels
                        .rotate(CreateOrientation.forDirectionalAxis(facing, alongFirst))));
            }
        }

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/directional.json"), encode(variants), java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
        assertEquals(12, variants.size(), "six facings times two axes, and none of them dropped");
    }

    // ---- the tables themselves ---------------------------------------------------------------------------------

    @Test
    void theYawOffsetForFacingBlocksIsPreserved() {
        // toYRot() says where a player looks; a block model faces the other way. Losing this +180 turns every
        // machine in the world around, and nothing about it fails to compile.
        assertEquals(0, CreateOrientation.forHorizontalFacing(Direction.NORTH).y());
        assertEquals(90, CreateOrientation.forHorizontalFacing(Direction.EAST).y());
        assertEquals(180, CreateOrientation.forHorizontalFacing(Direction.SOUTH).y());
        assertEquals(270, CreateOrientation.forHorizontalFacing(Direction.WEST).y());
    }

    @Test
    void theDirectionalAxisYawIsDeliberatelyNotOffset() {
        // The asymmetry with forHorizontalFacing is in the original: these models are authored facing the other
        // way. A migration that "tidied" it would rotate every deployer by half a turn.
        assertEquals(270, CreateOrientation.forDirectionalAxis(Direction.EAST, false).y());
        assertEquals(90, CreateOrientation.forHorizontalFacing(Direction.EAST).y());
    }

    @Test
    void verticalAndHorizontalDeployerModelsAreChosenByTheSameRuleAsBefore() {
        assertTrue(CreateOrientation.directionalAxisUsesVerticalModel(Direction.NORTH, false));
        assertTrue(!CreateOrientation.directionalAxisUsesVerticalModel(Direction.EAST, false));
        assertTrue(CreateOrientation.directionalAxisUsesVerticalModel(Direction.EAST, true));
        assertTrue(!CreateOrientation.directionalAxisUsesVerticalModel(Direction.DOWN, false),
                "a vertically placed one never uses the vertical model");
    }

    @Test
    void anAxisBlockIsTippedForEveryAxisButY() {
        assertEquals(0, CreateOrientation.forAxis(Axis.Y).x());
        assertEquals(90, CreateOrientation.forAxis(Axis.X).x());
        assertEquals(90, CreateOrientation.forAxis(Axis.Z).x());
        assertEquals(90, CreateOrientation.forAxis(Axis.X).y());
        assertEquals(180, CreateOrientation.forAxis(Axis.Z).y());
    }

    @Test
    void aHorizontalWheelIsAlwaysTippedAQuarterTurn() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertEquals(90, CreateOrientation.forHorizontalWheel(facing).x());
            assertEquals(CreateOrientation.forHorizontalFacing(facing).y(),
                    CreateOrientation.forHorizontalWheel(facing).y());
        }
    }

    /** A rotation that is not a right angle is a mistake in the table, not a value to round into one. */
    @Test
    void aNonRightAngleIsRefusedRatherThanRounded() {
        assertThrows(IllegalArgumentException.class, () -> CreateOrientation.quadrant(45));
        assertEquals(com.mojang.math.Quadrant.R270, CreateOrientation.quadrant(-90),
            "negative right angles are still right angles");
    }

    // ---- the oracle has to be able to fail ---------------------------------------------------------------------

    /**
     * A deliberately wrong table must be caught. Without this, every test above would pass just as happily on a
     * comparator that returned "equivalent" for everything.
     */
    @Test
    void aWrongRotationIsCaughtByTheSameComparison() {
        MultiVariant model = CreateBlockStateModels.standardModel(CREATE, "shaft");
        Map<String, MultiVariant> broken = new LinkedHashMap<>();
        broken.put(key(AXIS, Axis.X),
                model.with(CreateBlockStateModels.rotate(new CreateOrientation.Rotation(90, 0))));
        broken.put(key(AXIS, Axis.Y), model);
        broken.put(key(AXIS, Axis.Z),
                model.with(CreateBlockStateModels.rotate(new CreateOrientation.Rotation(90, 180))));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/axis_block.json"), encode(broken), java.util.List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
        assertTrue(comparison.differences().stream().anyMatch(text -> text.contains("axis=x")));
    }

    @Test
    void aDroppedVariantIsCaughtByTheSameComparison() {
        MultiVariant model = CreateBlockStateModels.standardModel(CREATE, "shaft");
        Map<String, MultiVariant> incomplete = Map.of(key(AXIS, Axis.Y), model);

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/axis_block.json"), encode(incomplete), java.util.List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
    }

    /** Model identifiers are built the way Create lays its resources out, not guessed. */
    @Test
    void modelIdentifiersFollowCreatesLayout() {
        assertEquals(Identifier.fromNamespaceAndPath(CREATE, "block/shaft"),
                CreateBlockStateModels.standardModel(CREATE, "shaft").variants().unwrap().getFirst()
                        .value().modelLocation());
        assertEquals(Identifier.fromNamespaceAndPath(CREATE, "block/deployer/vertical"),
                CreateBlockStateModels.partialModel(CREATE, "deployer", "vertical").variants().unwrap()
                        .getFirst().value().modelLocation());
    }

    // ---- multipart (§8) ---------------------------------------------------------------------------------------

    /**
     * A multipart case encodes the same thing the old builder's chained {@code .condition(...)} calls did: a set
     * of terms that must all hold. This assembles the girder's cases the way the migrated generator does and
     * compares the meaning against the frozen resource.
     */
    private static String encodeMultipart(java.util.List<java.util.Map.Entry<String, MultiVariant>> cases) {
        com.google.gson.JsonArray array = new com.google.gson.JsonArray();
        for (var entry : cases) {
            JsonObject caseJson = new JsonObject();
            var variants = entry.getValue().variants().unwrap();
            assertEquals(1, variants.size(), "Create applies exactly one model per multipart case");
            caseJson.add("apply", Variant.CODEC.encodeStart(JsonOps.INSTANCE, variants.getFirst().value())
                    .getOrThrow(message -> new AssertionError("could not encode variant: " + message)));
            if (!entry.getKey().isEmpty()) {
                JsonObject when = new JsonObject();
                for (String term : entry.getKey().split(",")) {
                    String[] kv = term.split("=");
                    when.addProperty(kv[0], kv[1]);
                }
                caseJson.add("when", when);
            }
            array.add(caseJson);
        }
        JsonObject root = new JsonObject();
        root.add("multipart", array);
        return new GsonBuilder().create().toJson(root);
    }

    private static java.util.Map.Entry<String, MultiVariant> part(String when, MultiVariant model) {
        return java.util.Map.entry(when, model);
    }

    @Test
    void aRotatedMultipartCaseKeepsBothItsConditionAndItsAngle() {
        MultiVariant base = CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block");
        var generated = encodeMultipart(java.util.List.of(
                part("axis=z", base),
                part("axis=x", base.with(CreateBlockStateModels.rotate(new CreateOrientation.Rotation(0, 90)))),
                part("top=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_top")),
                part("bottom=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_bottom"))));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/multipart_girder_shaft.json"), generated, java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    @Test
    void multipleTermsInOneCaseAllHaveToHold() {
        var generated = encodeMultipart(java.util.List.of(
                part("x=false,z=false", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_pole")),
                part("x=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_x")),
                part("z=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_z")),
                part("top=true,x=true,z=false", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_top")),
                part("bottom=true,x=true,z=false", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_bottom")),
                part("top=true,x=false,z=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_top")),
                part("bottom=true,x=false,z=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_bottom")),
                part("x=true,z=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder", "block_cross"))));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/multipart_girder.json"), generated, java.util.List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    /** A dropped term widens the case to states it must not apply to, and the oracle has to see that. */
    @Test
    void aDroppedConditionTermIsCaughtByTheSameComparison() {
        MultiVariant base = CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block");
        var generated = encodeMultipart(java.util.List.of(
                part("axis=z", base),
                part("axis=x", base.with(CreateBlockStateModels.rotate(new CreateOrientation.Rotation(0, 90)))),
                part("", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_top")),
                part("bottom=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_bottom"))));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/multipart_girder_shaft.json"), generated, java.util.List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
    }

    /** A case that loses its rotation renders the girder facing the wrong way and compiles perfectly. */
    @Test
    void aMultipartCaseThatLosesItsRotationIsCaught() {
        MultiVariant base = CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block");
        var generated = encodeMultipart(java.util.List.of(
                part("axis=z", base),
                part("axis=x", base),
                part("top=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_top")),
                part("bottom=true", CreateBlockStateModels.partialModel(CREATE, "metal_girder_encased_shaft", "block_bottom"))));

        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/multipart_girder_shaft.json"), generated, java.util.List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
        assertTrue(comparison.differences().stream().anyMatch(text -> text.contains("axis=x")));
    }
}
