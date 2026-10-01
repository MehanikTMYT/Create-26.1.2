package com.simibubi.create.foundation.utility;

import net.minecraft.world.level.Level;

/**
 * Whether clocks tell the time in a level.
 *
 * <p>PORT(26.1): {@code DimensionType#natural()} is gone, and nothing in the dimension type or the environment
 * attributes replaces it. Vanilla's own clock now decides this in data: {@code items/clock.json} selects on
 * {@code minecraft:context_dimension} and only {@code minecraft:overworld} reads the day time - every other
 * dimension spins at random. Create's clocks follow the same rule, so they agree with the vanilla clock held next
 * to them. (Modded dimensions that declared {@code natural: true} in 1.21.1 now count as unnatural, exactly as
 * they do for the vanilla clock.)
 */
public final class DimensionClocks {

	private DimensionClocks() {
	}

	public static boolean tellsTime(Level level) {
		return level.dimension() == Level.OVERWORLD;
	}
}
