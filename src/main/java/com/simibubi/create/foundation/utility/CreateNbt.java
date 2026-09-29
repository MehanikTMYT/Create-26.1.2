package com.simibubi.create.foundation.utility;

import net.minecraft.nbt.CompoundTag;
import com.simibubi.create.foundation.utility.CreateNbt;

/**
 * NBT helpers Catnip 26.1 no longer provides.
 *
 * {@code CreateNbt.writeEnum} and {@code CreateNbt.readEnum} were dropped from Catnip's public helper,
 * and Create calls them from 42 files. They are restored here rather than added back to Catnip for the
 * same reason as the other boundary helpers in this port: a shared dependency does not grow API for a
 * single consumer.
 *
 * The implementations are not reconstructed from the method names - they are the original bodies, taken
 * from the reference port's copy of the same helper. That matters more than usual here, because the
 * exact encoding is a save-compatibility contract: enums are stored by {@link Enum#name()}, and a read
 * that finds nothing falls back to the <em>first</em> constant rather than to null. Both details are
 * preserved. Writing the ordinal instead, or returning null on a miss, would compile and would quietly
 * corrupt existing worlds.
 */
public final class CreateNbt {

	private CreateNbt() {
	}

	public static <T extends Enum<?>> void writeEnum(CompoundTag nbt, String key, T enumConstant) {
		nbt.putString(key, enumConstant.name());
	}

	public static <T extends Enum<?>> T readEnum(CompoundTag nbt, String key, Class<T> enumClass) {
		T[] enumConstants = enumClass.getEnumConstants();
		if (enumConstants == null)
			throw new IllegalArgumentException("Non-Enum class passed to readEnum: " + enumClass.getName());
		if (nbt.contains(key)) {
			String name = nbt.getStringOr(key, "");
			for (T t : enumConstants)
				if (t.name()
					.equals(name))
					return t;
		}
		// Deliberate: the original falls back to the first constant, so a missing or unknown value keeps
		// behaving as the enum's default rather than throwing deep inside a block entity's load.
		return enumConstants[0];
	}
}
