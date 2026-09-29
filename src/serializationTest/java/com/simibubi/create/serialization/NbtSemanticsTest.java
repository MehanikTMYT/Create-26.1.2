package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;

/**
 * The claims Round 38's migration rests on, executed rather than read.
 *
 * <p>Eight hundred and eighty-nine call sites were rewritten on the strength of statements about what the old and new
 * NBT APIs do when a key is missing or holds the wrong type. Those statements came from reading Minecraft's source,
 * which is good evidence and is not proof: a misread line propagates silently into every one of those call sites, and
 * the compiler cannot see it. Every default and every absence rule the migration used is asserted here against the
 * real classes.
 *
 * <p>This set deliberately does not require Create to compile. Waiting for that is what left Round 38 with
 * {@code CREATE_SERIALIZATION_TESTS=NOT_RUN}, and the semantics being tested are the platform's, not Create's.
 */
class NbtSemanticsTest {

	// ---- absence: what the migration assumed the old API did, now asserted of the new -------------------------

	@Test
	void aMissingIntReadsAsTheDefaultTheMigrationNamed() {
		CompoundTag tag = new CompoundTag();
		assertEquals(0, tag.getIntOr("absent", 0), "getIntOr(k, 0) reproduces what 1.21.1 getInt returned");
		assertEquals(Optional.empty(), tag.getInt("absent"), "and absence is separately observable");
		assertEquals(7, tag.getIntOr("absent", 7), "the default is the caller's, not a fixed zero");
	}

	@Test
	void aMissingStringReadsAsEmpty() {
		CompoundTag tag = new CompoundTag();
		assertEquals("", tag.getStringOr("absent", ""));
		assertEquals(Optional.empty(), tag.getString("absent"));
	}

	@Test
	void aMissingBooleanReadsAsFalse() {
		CompoundTag tag = new CompoundTag();
		assertFalse(tag.getBooleanOr("absent", false));
		assertTrue(tag.getBooleanOr("absent", true), "and true when that is the stated default");
	}

	@Test
	void aMissingCompoundReadsAsEmptyRatherThanNull() {
		CompoundTag tag = new CompoundTag();
		CompoundTag child = tag.getCompoundOrEmpty("absent");
		assertTrue(child.isEmpty(), "1.21.1 returned a fresh empty tag here; the migration relies on that");
		assertEquals(Optional.empty(), tag.getCompound("absent"));
	}

	@Test
	void aMissingListReadsAsEmpty() {
		CompoundTag tag = new CompoundTag();
		assertTrue(tag.getListOrEmpty("absent").isEmpty());
	}

	@Test
	void aMissingUuidIsAnAbsenceAndTheMigrationTurnsItIntoAThrow() {
		CompoundTag tag = new CompoundTag();
		assertEquals(Optional.empty(), tag.read("owner", UUIDUtil.CODEC));

		// This is the shape the migration emitted for getUUID, whose 1.21.1 contract was to throw on absence.
		assertThrows(IllegalStateException.class,
			() -> tag.read("owner", UUIDUtil.CODEC)
				.orElseThrow(() -> new IllegalStateException("missing uuid: owner")));
	}

	// ---- wrong type: the platform behaviour change Round 38 documented ----------------------------------------

	@Test
	void aCompoundOfTheWrongTypeNowReadsAsEmptyInsteadOfThrowing() {
		CompoundTag tag = new CompoundTag();
		tag.putString("data", "not a compound");

		// 1.21.1 raised ReportedException here. 26.1.2 does not. The migration did not restore the old loudness,
		// and this test is what stops that decision from being forgotten.
		CompoundTag child = tag.getCompoundOrEmpty("data");
		assertTrue(child.isEmpty(), "a wrong-typed value is now indistinguishable from an absent one");
		assertEquals(Optional.empty(), tag.getCompound("data"));
	}

	@Test
	void aListOfTheWrongTypeAlsoReadsAsEmpty() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("entries", 5);
		assertTrue(tag.getListOrEmpty("entries").isEmpty());
	}

	@Test
	void aWrongTypedPrimitiveFallsBackToTheStatedDefault() {
		CompoundTag tag = new CompoundTag();
		tag.putString("count", "twelve");
		assertEquals(-1, tag.getIntOr("count", -1), "no exception, no coercion, just the default");
	}

	// ---- round trips ------------------------------------------------------------------------------------------

	@Test
	void primitivesSurviveAWriteThenRead() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("speed", 256);
		tag.putBoolean("running", true);
		tag.putString("label", "gearbox");
		tag.putFloat("stress", 12.5F);
		tag.putLong("ticks", 9_000_000_000L);

		assertEquals(256, tag.getIntOr("speed", 0));
		assertTrue(tag.getBooleanOr("running", false));
		assertEquals("gearbox", tag.getStringOr("label", ""));
		assertEquals(12.5F, tag.getFloatOr("stress", 0.0F));
		assertEquals(9_000_000_000L, tag.getLongOr("ticks", 0L));
	}

	@Test
	void aUuidSurvivesTheCodecRoundTripTheMigrationUses() {
		UUID original = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8");
		CompoundTag tag = new CompoundTag();
		tag.store("owner", UUIDUtil.CODEC, original);

		UUID recovered = tag.read("owner", UUIDUtil.CODEC)
			.orElseThrow(() -> new IllegalStateException("missing uuid: owner"));
		assertEquals(original, recovered, "the exact write/read pair the migration emitted for putUUID/getUUID");
	}

	@Test
	void aBlockPosSurvivesTheCodecRoundTripThatReplacedNbtUtils() {
		BlockPos original = new BlockPos(-1_204, 71, 88_301);
		CompoundTag tag = new CompoundTag();
		tag.store("controller", BlockPos.CODEC, original);

		assertEquals(original, tag.read("controller", BlockPos.CODEC).orElseThrow(),
			"NbtUtils.writeBlockPos was removed; this is what replaced it");
	}

	@Test
	void aNestedStructureSurvivesAndAbsenceStaysDistinguishable() {
		CompoundTag inner = new CompoundTag();
		inner.putInt("capacity", 4);
		CompoundTag outer = new CompoundTag();
		outer.put("tank", inner);

		assertEquals(4, outer.getCompoundOrEmpty("tank").getIntOr("capacity", 0));
		assertTrue(outer.getCompound("tank").isPresent());
		assertTrue(outer.getCompound("pump").isEmpty(), "a sibling that was never written stays absent");
	}

	@Test
	void aListSurvivesWithItsOrder() {
		ListTag list = new ListTag();
		list.add(StringTag.valueOf("first"));
		list.add(StringTag.valueOf("second"));
		CompoundTag tag = new CompoundTag();
		tag.put("steps", list);

		ListTag recovered = tag.getListOrEmpty("steps");
		assertEquals(2, recovered.size());
		assertEquals("first", recovered.getStringOr(0, ""));
		assertEquals("second", recovered.getStringOr(1, ""));
	}

	// ---- legacy fixture ---------------------------------------------------------------------------------------

	/**
	 * A tag in the shape Create wrote before the migration.
	 *
	 * <p>Built with the plain {@code put} calls that both versions share, so it is genuinely the old on-disk shape
	 * rather than an invented pseudo-format: 1.21.1 Create wrote a mechanical-press block entity's state with
	 * exactly these keys and types.
	 */
	private static CompoundTag legacyPressState() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("Speed", 64);
		tag.putBoolean("Running", true);
		tag.putInt("RunningTicks", 17);
		tag.putFloat("Stress", 4.0F);
		// A key that later versions stopped writing, and one that older ones never wrote.
		tag.putString("LegacyMode", "PRESS");
		return tag;
	}

	@Test
	void aLegacyTagIsReadableByTheMigratedAccessors() {
		CompoundTag legacy = legacyPressState();

		assertEquals(64, legacy.getIntOr("Speed", 0));
		assertTrue(legacy.getBooleanOr("Running", false));
		assertEquals(17, legacy.getIntOr("RunningTicks", 0));
		assertEquals(4.0F, legacy.getFloatOr("Stress", 0.0F));
		assertEquals("PRESS", legacy.getStringOr("LegacyMode", ""));
	}

	@Test
	void aFieldOlderSavesNeverWroteIsAnAbsenceAndNotACorruption() {
		CompoundTag legacy = legacyPressState();

		// The field a newer Create added. An old world simply does not have it, and the migration's rule is that
		// this is normal - not a damaged save.
		assertEquals(Optional.empty(), legacy.getInt("ProcessingTicks"));
		assertEquals(0, legacy.getIntOr("ProcessingTicks", 0), "reading it yields the documented default");
	}

	// ---- negative control (§34) ---------------------------------------------------------------------------------

	@Test
	void aRequiredFieldReaderRefusesAMalformedValueInsteadOfInventingOne() {
		CompoundTag malformed = new CompoundTag();
		malformed.putString("owner", "not-a-uuid-int-array");

		// If this ever starts returning a plausible UUID, the required-field contract has silently broken, and
		// every migrated getUUID site would be constructing state from garbage.
		assertThrows(IllegalStateException.class,
			() -> malformed.read("owner", UUIDUtil.CODEC)
				.orElseThrow(() -> new IllegalStateException("missing uuid: owner")),
			"a required field must fail loudly on malformed data, never fabricate a value");
	}

	@Test
	void theNegativeControlWouldActuallyFailIfTheReaderWereLenient() {
		// Proves the test above has teeth: the same malformed input read leniently produces a *usable* fallback,
		// which is precisely the outcome the required-field policy forbids.
		CompoundTag malformed = new CompoundTag();
		malformed.putString("owner", "not-a-uuid-int-array");

		UUID lenient = malformed.read("owner", UUIDUtil.CODEC).orElse(new UUID(0L, 0L));
		assertEquals(new UUID(0L, 0L), lenient, "a lenient reader silently yields a plausible-looking object");
		assertNotEquals(UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8"), lenient);
	}

	@Test
	void encodingThroughNbtOpsIsTheSameOperationTheHelpersPerform() {
		// The helpers introduced in Round 38 and 39 encode through NbtOps; asserting the codec pathway here keeps
		// their behaviour anchored even though the helpers themselves need registries a unit test cannot supply.
		BlockPos pos = new BlockPos(3, 4, 5);
		var encoded = BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).getOrThrow();
		assertEquals(pos, BlockPos.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
	}
}
