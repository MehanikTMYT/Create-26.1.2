package com.simibubi.create.foundation.utility;

import net.createmod.catnip.api.animation.LerpedFloat;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Bridges Create's {@link CompoundTag}-shaped internals to the {@link ValueInput}/{@link ValueOutput} lifecycle that
 * 26.1.2 gave entities and block entities.
 * <p>
 * <b>Why this is not a compatibility shim.</b> The platform ships this bridge itself, as {@link TagValueInput} and
 * {@link TagValueOutput}, precisely because the two representations are meant to be interchangeable at the edges: a
 * {@code ValueOutput} <em>is</em> a compound tag being written, and vanilla's own {@code saveWithFullMetadata}
 * builds one exactly this way. What this class adds is the two lines of ceremony - a problem reporter and a registry
 * lookup - that would otherwise be repeated at every call site, and a name for the operation.
 * <p>
 * <b>What it deliberately does not do</b> is invite the rest of Create to keep thinking in compound tags. Anywhere a
 * typed read or a codec is the right tool, {@code ValueInput} already offers it - {@code getIntOr}, {@code read(name,
 * codec)}, {@code childOrEmpty} - with the same names Round 38 migrated Create's own NBT code to. Routing such a call
 * through this class to reach {@code CompoundTag.getIntOr} would be a round trip through a representation nobody
 * needs. This exists for the boundary where an entity's vanilla lifecycle meets a Create structure that is genuinely
 * stored as a tag, and for nothing else.
 * <p>
 * Problems encountered while encoding or decoding are discarded rather than collected. That matches what the call
 * sites did before 26.1.2, where no reporter existed at all; collecting them would be a behaviour change, and
 * routing them somewhere useful is a separate piece of work with its own design.
 */
public final class ValueIo {

	private ValueIo() {
	}

	/** A {@link ValueOutput} that accumulates into a fresh tag. Pair with {@link #finish}. */
	public static TagValueOutput output(HolderLookup.Provider registries) {
		return TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
	}

	/** A {@link ValueOutput} for callers that have no registry access. Codec-backed writes will not work on it. */
	public static TagValueOutput outputWithoutRegistries() {
		return TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
	}

	/** The tag an {@link #output} has accumulated. */
	public static CompoundTag finish(TagValueOutput output) {
		return output.buildResult();
	}

	/** Reads an existing tag through the {@link ValueInput} lifecycle. */
	public static ValueInput input(HolderLookup.Provider registries, CompoundTag tag) {
		return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
	}

	/**
	 * Pushes a tag Create already built into the {@link ValueOutput} a vanilla lifecycle method was handed.
	 * <p>
	 * {@code store(CompoundTag)} is a NeoForge extension on the interface itself, so this is the supported path
	 * rather than a bridge invented here.
	 */
	public static void store(ValueOutput output, CompoundTag tag) {
		output.store(tag);
	}

	/**
	 * Recovers the tag behind a {@link ValueInput}, for the Create structures that are genuinely stored as one.
	 * <p>
	 * Vanilla exposes no such accessor - deliberately, because the abstraction is meant to hide the representation.
	 * NeoForge does, through {@code MapCodec.assumeMapUnsafe(CompoundTag.CODEC)}, and that is the mechanism used
	 * here. It is a boundary tool: a Create class that could read what it needs with {@code getIntOr} or a codec
	 * should do that instead of pulling the whole tag out.
	 * <p>
	 * An input carrying nothing readable yields an empty tag, matching what these call sites saw before 26.1.2 when
	 * an absent compound produced an empty one.
	 */
	public static CompoundTag toTag(ValueInput input) {
		return input.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC))
			.orElseGet(CompoundTag::new);
	}

	// ---- entity snapshots ----------------------------------------------------------------------------------
	//
	// Contraptions, carriages and cart assemblers keep whole entities as tags (seat passengers, the serialised
	// carriage entity). These are the old CompoundTag-taking Entity methods, expressed through the lifecycle above.

	/** {@code entity.saveAsPassenger(tag)}: the snapshot, or an empty tag if the entity refuses to be saved. */
	public static CompoundTag saveAsPassenger(Entity entity) {
		TagValueOutput output = output(entity.registryAccess());
		return entity.saveAsPassenger(output) ? finish(output) : new CompoundTag();
	}

	/** {@code entity.save(tag)}: the snapshot with its type id, or an empty tag if the entity refuses. */
	public static CompoundTag save(Entity entity) {
		TagValueOutput output = output(entity.registryAccess());
		return entity.save(output) ? finish(output) : new CompoundTag();
	}

	/** {@code entity.saveWithoutId(new CompoundTag())}. */
	public static CompoundTag saveWithoutId(Entity entity) {
		TagValueOutput output = output(entity.registryAccess());
		entity.saveWithoutId(output);
		return finish(output);
	}

	/** {@code entity.load(tag)}. */
	public static void load(Entity entity, CompoundTag tag) {
		entity.load(input(entity.registryAccess(), tag));
	}

	// ---- ValueIOSerializable (NeoForge's legacy ItemStackHandler & co.) -------------------------------------
	//
	// NeoForge 26.1 moved these from INBTSerializable (serializeNBT/deserializeNBT) to ValueIOSerializable. The tag
	// layout written through a TagValueOutput is the same one serializeNBT produced, so saved data stays readable.

	/** The old {@code serializable.serializeNBT(registries)}. */
	public static CompoundTag write(ValueIOSerializable serializable, HolderLookup.Provider registries) {
		TagValueOutput output = output(registries);
		serializable.serialize(output);
		return finish(output);
	}

	/** The old {@code serializable.deserializeNBT(registries, tag)}. */
	public static void read(ValueIOSerializable serializable, HolderLookup.Provider registries, CompoundTag tag) {
		serializable.deserialize(input(registries, tag));
	}

	// ---- Catnip LerpedFloat -------------------------------------------------------------------------------------
	//
	// Catnip 26.1 dropped LerpedFloat#writeNBT/readNBT for write(ValueOutput)/read(ValueInput, boolean). Create's
	// smart block entities still assemble their sync/save data as compound tags, so the old shapes live here. A
	// LerpedFloat only holds primitives, so no registry context is needed.

	/** The old {@code value.writeNBT()}. */
	public static CompoundTag write(LerpedFloat value) {
		TagValueOutput output = outputWithoutRegistries();
		value.write(output);
		return finish(output);
	}

	/** The old {@code value.readNBT(tag, clientPacket)}. */
	public static void read(LerpedFloat value, CompoundTag tag, boolean clientPacket) {
		value.read(input(RegistryAccess.EMPTY, tag), clientPacket);
	}
}
