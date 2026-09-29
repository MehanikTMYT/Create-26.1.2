package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.simibubi.create.serialization.GeneratedResourceSemantics.Verdict;

/**
 * The golden corpus and the comparison that will judge the Registrate datagen migration.
 *
 * <p>The fixtures are real output from Create's own generators, frozen out of {@code src/generated} before the
 * migration starts. They are copied rather than read in place on purpose: {@code runData} rewrites
 * {@code src/generated}, and a corpus that regenerates with the code it is meant to check proves nothing.
 *
 * <p>What these tests establish today is that the comparison is trustworthy: that it forgives what an API change
 * is entitled to change, and that it still fails on anything a player would see.
 */
class GeneratedResourceSemanticsTest {

    private static String golden(String path) {
        try (InputStream stream = GeneratedResourceSemanticsTest.class.getResourceAsStream("/golden/" + path)) {
            assertNotNull(stream, "missing golden fixture: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new AssertionError("golden fixture unreadable: " + path, failure);
        }
    }

    // ---- the corpus is present and covers what §27 asks for ---------------------------------------------------

    @Test
    void theCorpusCoversEveryShapeTheMigrationHasToReproduce() {
        for (String fixture : List.of(
                "blockstates/simple_cube.json",
                "blockstates/axis_block.json",
                "blockstates/directional.json",
                "blockstates/horizontal_directional.json",
                "blockstates/multipart_pane.json",
                "blockstates/multipart_bars.json",
                "models/block/simple_cube.json",
                "models/item/axis_block_item.json")) {
            assertFalse(golden(fixture).isBlank(), fixture + " must not be empty");
        }
    }

    // ---- what a format change is allowed to do -----------------------------------------------------------------

    /** Key order and whitespace carry no meaning, and a generator rewrite is entitled to change both. */
    @Test
    void reorderedKeysAndReformattingAreNotADifference() {
        String expected = golden("blockstates/axis_block.json");
        String reformatted = "{\"variants\":{"
                + "\"axis=z\":{\"y\":180,\"model\":\"create:block/shaft\",\"x\":90},"
                + "\"axis=y\":{\"model\":\"create:block/shaft\"},"
                + "\"axis=x\":{\"x\":90,\"y\":90,\"model\":\"create:block/shaft\"}}}";

        var comparison = GeneratedResourceSemantics.compareBlockStates(expected, reformatted, List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    /** An omitted default and an explicit one select the same model at the same angle. */
    @Test
    void anExplicitDefaultRotationEqualsAnOmittedOne() {
        String expected = "{\"variants\":{\"axis=y\":{\"model\":\"create:block/shaft\"}}}";
        String explicit = "{\"variants\":{\"axis=y\":{\"model\":\"create:block/shaft\",\"x\":0,\"y\":0,"
                + "\"uvlock\":false,\"weight\":1}}}";

        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT,
                GeneratedResourceSemantics.compareBlockStates(expected, explicit, List.of()).verdict());
    }

    /** Property order inside a variant key is a writing choice; the key selects the same states either way. */
    @Test
    void propertyOrderInsideAVariantKeyIsNotADifference() {
        String expected = "{\"variants\":{\"axis_along_first=false,facing=north\":{\"model\":\"create:block/x\"}}}";
        String swapped = "{\"variants\":{\"facing=north,axis_along_first=false\":{\"model\":\"create:block/x\"}}}";

        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT,
                GeneratedResourceSemantics.compareBlockStates(expected, swapped, List.of()).verdict());
    }

    /** Multipart cases all apply, so the order they are listed in cannot change what is rendered. */
    @Test
    void multipartCaseOrderIsNotADifference() {
        String expected = golden("blockstates/multipart_pane.json");
        var meaning = GeneratedResourceSemantics.readBlockState(expected);
        assertTrue(meaning.isMultipart());

        StringBuilder reversed = new StringBuilder("{\"multipart\":[");
        List<GeneratedResourceSemantics.MultipartCase> cases = meaning.multipart();
        for (int i = cases.size() - 1; i >= 0; i--) {
            var entry = cases.get(i);
            if (i < cases.size() - 1) {
                reversed.append(',');
            }
            reversed.append("{\"apply\":{\"model\":\"").append(entry.applied().get(0).model()).append('"');
            if (entry.applied().get(0).y() != 0) {
                reversed.append(",\"y\":").append(entry.applied().get(0).y());
            }
            reversed.append('}');
            if (!entry.condition().isEmpty()) {
                String[] parts = entry.condition().split("=");
                reversed.append(",\"when\":{\"").append(parts[0]).append("\":\"").append(parts[1]).append("\"}");
            }
            reversed.append('}');
        }
        reversed.append("]}");

        var comparison = GeneratedResourceSemantics.compareBlockStates(expected, reversed.toString(), List.of());
        assertEquals(Verdict.SEMANTICALLY_EQUIVALENT, comparison.verdict(), comparison.differences().toString());
    }

    // ---- what it must still catch --------------------------------------------------------------------------------

    /** A wrong rotation is invisible in a byte diff of a reformatted file and very visible in the world. */
    @Test
    void aLostRotationIsARegression() {
        String expected = golden("blockstates/axis_block.json");
        String broken = expected.replace("\"x\": 90,\n      \"y\": 90", "\"x\": 90,\n      \"y\": 0");

        var comparison = GeneratedResourceSemantics.compareBlockStates(expected, broken, List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
        assertTrue(comparison.differences().stream().anyMatch(text -> text.startsWith("variant axis=x")));
    }

    @Test
    void aMissingVariantIsARegression() {
        String expected = golden("blockstates/horizontal_directional.json");
        var meaning = GeneratedResourceSemantics.readBlockState(expected);
        String key = meaning.variants().keySet().iterator().next();
        var model = meaning.variants().get(key).get(0);
        String onlyOne = "{\"variants\":{\"" + key + "\":{\"model\":\"" + model.model() + "\","
                + "\"y\":" + model.y() + "}}}";

        var comparison = GeneratedResourceSemantics.compareBlockStates(expected, onlyOne, List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
        assertTrue(comparison.differences().size() >= 3, "every dropped facing is reported, not just the first");
    }

    @Test
    void aChangedMultipartConditionIsARegression() {
        String expected = golden("blockstates/multipart_bars.json");
        String broken = expected.replaceFirst("\"north\": \"true\"", "\"north\": \"false\"");

        var comparison = GeneratedResourceSemantics.compareBlockStates(expected, broken, List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
    }

    @Test
    void aChangedModelParentOrTextureIsARegression() {
        String expected = golden("models/block/simple_cube.json");
        String reparented = expected.replace("cube_all", "cube_bottom_top");
        String retextured = expected.replace("create:block/andesite_casing", "create:block/brass_casing");

        assertEquals(Verdict.SEMANTIC_REGRESSION,
                GeneratedResourceSemantics.compareModels(expected, reparented, List.of()).verdict());
        assertEquals(Verdict.SEMANTIC_REGRESSION,
                GeneratedResourceSemantics.compareModels(expected, retextured, List.of()).verdict());
    }

    /** A block item that stops pointing at its block renders as a missing model in every inventory. */
    @Test
    void anItemModelThatLosesItsParentIsARegression() {
        String expected = golden("models/item/axis_block_item.json");
        assertEquals("create:block/shaft", GeneratedResourceSemantics.readModel(expected).parent());

        var comparison = GeneratedResourceSemantics.compareModels(expected, "{}", List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
    }

    /** Custom-loader metadata is meaning: a model that loses its loader renders as an ordinary cube. */
    @Test
    void losingACustomLoaderIsARegression() {
        String expected = "{\"loader\":\"create:cts\",\"parent\":\"minecraft:block/cube_all\","
                + "\"textures\":{\"all\":\"create:block/x\"}}";
        String withoutLoader = "{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"create:block/x\"}}";

        var comparison = GeneratedResourceSemantics.compareModels(expected, withoutLoader, List.of());
        assertEquals(Verdict.SEMANTIC_REGRESSION, comparison.verdict());
        assertTrue(comparison.differences().contains("loader missing: loader"));
    }

    // ---- an intended difference has to be declared, never inferred -----------------------------------------------

    @Test
    void anIntendedDifferenceMustBeDeclaredToCountAsOne() {
        String expected = golden("models/block/simple_cube.json");
        String renamed = expected.replace("create:block/andesite_casing", "create:block/andesite_casing_new");
        String declaration = "texture all: create:block/andesite_casing -> create:block/andesite_casing_new";

        assertEquals(Verdict.SEMANTIC_REGRESSION,
                GeneratedResourceSemantics.compareModels(expected, renamed, List.of()).verdict(),
                "an undeclared change is a regression however plausible it looks");
        assertEquals(Verdict.SEMANTIC_DIFFERENCE_INTENTIONAL,
                GeneratedResourceSemantics.compareModels(expected, renamed, List.of(declaration)).verdict());
    }

    /** Unparseable output is UNKNOWN and never a pass: an empty file differs from nothing at all. */
    @Test
    void unreadableOutputIsUnknownRatherThanEquivalent() {
        var comparison = GeneratedResourceSemantics.compareBlockStates(
                golden("blockstates/simple_cube.json"), "not json", List.of());
        assertEquals(Verdict.UNKNOWN, comparison.verdict());
    }

    /** Every fixture in the corpus compares equal to itself - the harness has no false positives of its own. */
    @Test
    void everyFixtureIsEquivalentToItself() {
        for (String fixture : List.of("blockstates/simple_cube.json", "blockstates/axis_block.json",
                "blockstates/directional.json", "blockstates/horizontal_directional.json",
                "blockstates/multipart_pane.json", "blockstates/multipart_bars.json")) {
            String json = golden(fixture);
            assertEquals(Verdict.SEMANTICALLY_EQUIVALENT,
                    GeneratedResourceSemantics.compareBlockStates(json, json, List.of()).verdict(), fixture);
        }
        for (String fixture : List.of("models/block/simple_cube.json", "models/item/axis_block_item.json")) {
            String json = golden(fixture);
            assertEquals(Verdict.SEMANTICALLY_EQUIVALENT,
                    GeneratedResourceSemantics.compareModels(json, json, List.of()).verdict(), fixture);
        }
    }

    /** The directional fixture really does carry a full property matrix, so the corpus is not trivially easy. */
    @Test
    void theDirectionalFixtureExercisesAMultiPropertyStateMatrix() {
        var meaning = GeneratedResourceSemantics.readBlockState(golden("blockstates/directional.json"));
        assertTrue(meaning.variants().size() >= 12, "a two-property directional block has at least twelve states");
        assertTrue(meaning.variants().keySet().stream().allMatch(key -> key.contains(",")),
                "each key combines more than one property");
        assertTrue(meaning.variants().values().stream().flatMap(List::stream).anyMatch(model -> model.x() != 0),
                "and at least one state carries a rotation");
    }
}
