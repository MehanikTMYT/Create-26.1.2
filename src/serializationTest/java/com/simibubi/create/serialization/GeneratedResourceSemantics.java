package com.simibubi.create.serialization;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The meaning of a generated blockstate or model file, separated from the way it happens to be written down.
 *
 * <p>The Registrate datagen migration replaces the whole generator vocabulary, and the JSON it emits will not be
 * byte-identical to what the old generators produced: key order, defaulted fields and formatting are all free to
 * change. Comparing bytes would therefore report a difference on every single file and prove nothing.
 *
 * <p>What must not change is the meaning: which model each state maps to, at what rotation, under which
 * conditions, and what textures that model resolves. This class reduces a file to exactly that, so a comparison
 * answers "does the game load the same thing" rather than "did the writer format it the same way".
 *
 * <p>Normalisation is deliberately narrow. Defaults are filled in ({@code x}, {@code y} and {@code uvlock} are
 * omitted when they are zero or false), property lists within a variant key are sorted, and object key order is
 * discarded. Nothing else is touched: a different model id, a different rotation or a different condition stays a
 * difference, because each of those changes what a player sees.
 */
public final class GeneratedResourceSemantics {

    /** One applied model, with every implicit default made explicit. */
    public record AppliedModel(String model, int x, int y, boolean uvlock, int weight) {
        @Override
        public String toString() {
            return model + "@x" + x + ",y" + y + (uvlock ? ",uvlock" : "") + (weight == 1 ? "" : ",w" + weight);
        }
    }

    /** A blockstate's meaning: either variants keyed by a normalised property set, or multipart cases. */
    public record BlockStateMeaning(Map<String, List<AppliedModel>> variants, List<MultipartCase> multipart) {
        public boolean isMultipart() {
            return !multipart.isEmpty();
        }
    }

    /**
     * One multipart case.
     *
     * @param condition normalised condition text; empty when the case applies unconditionally
     * @param applied   the models it applies
     */
    public record MultipartCase(String condition, List<AppliedModel> applied) {}

    /** A model's meaning: what it inherits, what it paints with, and any loader metadata. */
    public record ModelMeaning(String parent, Map<String, String> textures, Map<String, String> loaderMetadata) {}

    private GeneratedResourceSemantics() {
    }

    public static BlockStateMeaning readBlockState(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, List<AppliedModel>> variants = new TreeMap<>();
        List<MultipartCase> multipart = new ArrayList<>();

        if (root.has("variants")) {
            JsonObject object = root.getAsJsonObject("variants");
            for (String key : object.keySet()) {
                variants.put(normaliseVariantKey(key), appliedModels(object.get(key)));
            }
        }
        if (root.has("multipart")) {
            for (JsonElement element : root.getAsJsonArray("multipart")) {
                JsonObject entry = element.getAsJsonObject();
                multipart.add(new MultipartCase(
                        entry.has("when") ? normaliseCondition(entry.get("when")) : "",
                        appliedModels(entry.get("apply"))));
            }
        }
        return new BlockStateMeaning(variants, List.copyOf(multipart));
    }

    public static ModelMeaning readModel(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, String> textures = new TreeMap<>();
        if (root.has("textures")) {
            JsonObject object = root.getAsJsonObject("textures");
            for (String key : object.keySet()) {
                textures.put(key, object.get(key).getAsString());
            }
        }
        Map<String, String> loader = new TreeMap<>();
        for (String key : root.keySet()) {
            // Custom-loader metadata is part of the meaning: a model that loses its loader renders as a cube.
            if (key.equals("loader") || key.startsWith("neoforge:") || key.startsWith("forge:")) {
                loader.put(key, root.get(key).toString());
            }
        }
        return new ModelMeaning(root.has("parent") ? root.get("parent").getAsString() : null, textures, loader);
    }

    /**
     * A variant key reduced to its property set.
     * <p>
     * {@code "axis=x,facing=north"} and {@code "facing=north,axis=x"} select the same states, and a generator is
     * free to emit either. The empty key - the single default variant - stays empty.
     */
    static String normaliseVariantKey(String key) {
        if (key.isBlank()) {
            return "";
        }
        return String.join(",", new TreeSet<>(List.of(key.split(","))));
    }

    /**
     * A multipart condition reduced to a canonical string.
     * <p>
     * {@code OR} lists keep their alternatives but not their order, because a condition is a set of alternatives
     * and evaluating it does not depend on which was written first.
     */
    static String normaliseCondition(JsonElement when) {
        JsonObject object = when.getAsJsonObject();
        if (object.has("OR")) {
            List<String> alternatives = new ArrayList<>();
            for (JsonElement alternative : object.getAsJsonArray("OR")) {
                alternatives.add(normaliseCondition(alternative));
            }
            return "OR[" + String.join("|", new TreeSet<>(alternatives)) + "]";
        }
        if (object.has("AND")) {
            List<String> parts = new ArrayList<>();
            for (JsonElement part : object.getAsJsonArray("AND")) {
                parts.add(normaliseCondition(part));
            }
            return "AND[" + String.join("|", new TreeSet<>(parts)) + "]";
        }
        Map<String, String> sorted = new TreeMap<>();
        for (String key : object.keySet()) {
            sorted.put(key, object.get(key).getAsString());
        }
        StringBuilder text = new StringBuilder();
        sorted.forEach((key, value) -> text.append(text.isEmpty() ? "" : ",").append(key).append('=').append(value));
        return text.toString();
    }

    private static List<AppliedModel> appliedModels(JsonElement element) {
        List<AppliedModel> applied = new ArrayList<>();
        if (element.isJsonArray()) {
            for (JsonElement entry : (JsonArray) element) {
                applied.add(appliedModel(entry.getAsJsonObject()));
            }
        } else {
            applied.add(appliedModel(element.getAsJsonObject()));
        }
        return List.copyOf(applied);
    }

    private static AppliedModel appliedModel(JsonObject object) {
        return new AppliedModel(
                object.get("model").getAsString(),
                object.has("x") ? object.get("x").getAsInt() : 0,
                object.has("y") ? object.get("y").getAsInt() : 0,
                object.has("uvlock") && object.get("uvlock").getAsBoolean(),
                object.has("weight") ? object.get("weight").getAsInt() : 1);
    }

    // ---- comparison (§33) -------------------------------------------------------------------------------------

    /** How one generated file compares with its known-good counterpart. */
    public enum Verdict {
        /** Byte-different, meaning-identical. The expected outcome of an API migration. */
        SEMANTICALLY_EQUIVALENT,
        /** A difference the migration intends and a human has accepted. Never inferred - it must be declared. */
        SEMANTIC_DIFFERENCE_INTENTIONAL,
        /** A difference that changes what the game loads and nobody declared. */
        SEMANTIC_REGRESSION,
        /** The comparison could not be made. Not a pass. */
        UNKNOWN
    }

    public record Comparison(Verdict verdict, List<String> differences) {}

    /**
     * Compares two blockstates by meaning.
     * <p>
     * Differences are listed individually rather than collapsed into one verdict, because "one variant lost its
     * rotation" and "every model id changed" need entirely different responses and a single boolean hides which
     * one happened.
     */
    public static Comparison compareBlockStates(String expected, String actual, List<String> declaredIntentional) {
        BlockStateMeaning a;
        BlockStateMeaning b;
        try {
            a = readBlockState(expected);
            b = readBlockState(actual);
        } catch (RuntimeException unreadable) {
            return new Comparison(Verdict.UNKNOWN, List.of("unreadable: " + unreadable.getMessage()));
        }

        List<String> differences = new ArrayList<>();
        if (a.isMultipart() != b.isMultipart()) {
            differences.add("one is multipart and the other is not");
        } else if (a.isMultipart()) {
            compareMultipart(a.multipart(), b.multipart(), differences);
        } else {
            compareVariants(a.variants(), b.variants(), differences);
        }
        return verdictOf(differences, declaredIntentional);
    }

    public static Comparison compareModels(String expected, String actual, List<String> declaredIntentional) {
        ModelMeaning a;
        ModelMeaning b;
        try {
            a = readModel(expected);
            b = readModel(actual);
        } catch (RuntimeException unreadable) {
            return new Comparison(Verdict.UNKNOWN, List.of("unreadable: " + unreadable.getMessage()));
        }

        List<String> differences = new ArrayList<>();
        if (!Objects.equals(a.parent(), b.parent())) {
            differences.add("parent: " + a.parent() + " -> " + b.parent());
        }
        compareMaps("texture", a.textures(), b.textures(), differences);
        compareMaps("loader", a.loaderMetadata(), b.loaderMetadata(), differences);
        return verdictOf(differences, declaredIntentional);
    }

    private static Comparison verdictOf(List<String> differences, List<String> declaredIntentional) {
        if (differences.isEmpty()) {
            return new Comparison(Verdict.SEMANTICALLY_EQUIVALENT, List.of());
        }
        List<String> undeclared = new ArrayList<>(differences);
        undeclared.removeIf(declaredIntentional::contains);
        return undeclared.isEmpty()
                ? new Comparison(Verdict.SEMANTIC_DIFFERENCE_INTENTIONAL, List.copyOf(differences))
                : new Comparison(Verdict.SEMANTIC_REGRESSION, List.copyOf(undeclared));
    }

    private static void compareVariants(Map<String, List<AppliedModel>> expected,
            Map<String, List<AppliedModel>> actual, List<String> differences) {
        for (String key : new TreeSet<>(expected.keySet())) {
            if (!actual.containsKey(key)) {
                differences.add("variant missing: " + key);
            } else if (!expected.get(key).equals(actual.get(key))) {
                differences.add("variant " + key + ": " + expected.get(key) + " -> " + actual.get(key));
            }
        }
        for (String key : new TreeSet<>(actual.keySet())) {
            if (!expected.containsKey(key)) {
                differences.add("variant added: " + key);
            }
        }
    }

    private static void compareMultipart(List<MultipartCase> expected, List<MultipartCase> actual,
            List<String> differences) {
        // Multipart cases all apply, so their order in the file does not change what is rendered. They are
        // compared as a set of (condition -> models) pairs rather than positionally.
        Map<String, List<AppliedModel>> a = byCondition(expected);
        Map<String, List<AppliedModel>> b = byCondition(actual);
        for (String condition : new TreeSet<>(a.keySet())) {
            if (!b.containsKey(condition)) {
                differences.add("multipart case missing: when " + (condition.isEmpty() ? "(always)" : condition));
            } else if (!a.get(condition).equals(b.get(condition))) {
                differences.add("multipart " + condition + ": " + a.get(condition) + " -> " + b.get(condition));
            }
        }
        for (String condition : new TreeSet<>(b.keySet())) {
            if (!a.containsKey(condition)) {
                differences.add("multipart case added: when " + (condition.isEmpty() ? "(always)" : condition));
            }
        }
    }

    private static Map<String, List<AppliedModel>> byCondition(List<MultipartCase> cases) {
        Map<String, List<AppliedModel>> byCondition = new LinkedHashMap<>();
        for (MultipartCase entry : cases) {
            byCondition.merge(entry.condition(), entry.applied(), (first, second) -> {
                List<AppliedModel> merged = new ArrayList<>(first);
                merged.addAll(second);
                return merged;
            });
        }
        return byCondition;
    }

    private static void compareMaps(String label, Map<String, String> expected, Map<String, String> actual,
            List<String> differences) {
        for (String key : new TreeSet<>(expected.keySet())) {
            if (!actual.containsKey(key)) {
                differences.add(label + " missing: " + key);
            } else if (!expected.get(key).equals(actual.get(key))) {
                differences.add(label + " " + key + ": " + expected.get(key) + " -> " + actual.get(key));
            }
        }
        for (String key : new TreeSet<>(actual.keySet())) {
            if (!expected.containsKey(key)) {
                differences.add(label + " added: " + key);
            }
        }
    }
}
