package com.simibubi.create.foundation.utility;

import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Reading and writing an item stack that is allowed to be empty.
 * <p>
 * 26.1.2 removed {@code ItemStack.saveOptional} and {@code ItemStack.parseOptional}; the platform now expresses the
 * same thing as {@link ItemStack#OPTIONAL_CODEC}, encoded through a registry-aware ops. Create does this in about
 * fifty places - filters, depots, schedules, contraption inventories - and spelling the codec dance out at each of
 * them would bury the intent under ceremony.
 * <p>
 * This is a domain concept Create actually has, which is the only reason it exists as a helper: <em>a slot that may
 * legitimately hold nothing</em>. It is not a compatibility shim for a removed method, and deliberately does not
 * re-create the old names or the old signatures. Anything that is <em>not</em> "may be empty" - a required stack, a
 * malformed one - is not this helper's business and is handled where the invariant lives.
 * <p>
 * Absence and emptiness are treated the same on read, because that is what the old API did and what the callers
 * expect: an absent tag and a stored empty stack both mean "nothing here".
 */
public final class NbtStacks {

	private NbtStacks() {
	}

	/** Encodes a stack, empty included, as a tag suitable for {@link CompoundTag#put}. */
	public static Tag writeOptional(HolderLookup.Provider registries, ItemStack stack) {
		return ItemStack.OPTIONAL_CODEC
			.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
			.getOrThrow(message -> new IllegalStateException("could not write item stack: " + message));
	}

	/**
	 * Decodes a stack written by {@link #writeOptional}, or {@link ItemStack#EMPTY} when the tag is absent.
	 * <p>
	 * Malformed content also yields empty rather than throwing. That matches the behaviour Create relied on before
	 * 26.1.2 and keeps one bad stack in a saved world from taking the whole block entity - or the whole save - with
	 * it. Where a stack is genuinely required, the caller checks; that decision belongs to the caller, not here.
	 */
	public static ItemStack readOptional(HolderLookup.Provider registries, CompoundTag tag) {
		if (tag == null || tag.isEmpty()) {
			return ItemStack.EMPTY;
		}
		return ItemStack.OPTIONAL_CODEC
			.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
			.result()
			.orElse(ItemStack.EMPTY);
	}

	/** As {@link #readOptional}, for callers that already hold the optional the new NBT API hands back. */
	public static ItemStack readOptional(HolderLookup.Provider registries, Optional<CompoundTag> tag) {
		return tag.map(present -> readOptional(registries, present)).orElse(ItemStack.EMPTY);
	}

	// ---- fluids ----------------------------------------------------------------------------------------------
	//
	// FluidStack lost saveOptional/parseOptional the same way; tanks, pipes, basins and mounted storage store
	// "maybe no fluid" exactly like the item slots above, through FluidStack.OPTIONAL_CODEC.

	/** Encodes a fluid stack, empty included, as a tag suitable for {@link CompoundTag#put}. */
	public static Tag writeOptional(HolderLookup.Provider registries, FluidStack stack) {
		return FluidStack.OPTIONAL_CODEC
			.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
			.getOrThrow(message -> new IllegalStateException("could not write fluid stack: " + message));
	}

	/** Decodes a fluid stack written by {@link #writeOptional(HolderLookup.Provider, FluidStack)}; see {@link #readOptional}. */
	public static FluidStack readOptionalFluid(HolderLookup.Provider registries, CompoundTag tag) {
		if (tag == null || tag.isEmpty()) {
			return FluidStack.EMPTY;
		}
		return FluidStack.OPTIONAL_CODEC
			.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
			.result()
			.orElse(FluidStack.EMPTY);
	}
}
