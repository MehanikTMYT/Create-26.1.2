package com.simibubi.create.foundation.block;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.redstone.Orientation;

/**
 * PORT(26.1): {@code neighborChanged} lost its {@code fromPos} parameter. The only remaining trace of the source is
 * the optional {@link Orientation}, which vanilla fills in solely under the redstone experiments; its front points
 * from the source towards the updated block. Without it the source is unknown, and Create's "was it my attached
 * neighbour?" filters must conservatively assume it may have been - they all re-check real world state afterwards,
 * so the only cost is an occasional extra check.
 */
public final class NeighborUpdate {

	private NeighborUpdate() {
	}

	/** The position the update came from, or {@code null} when the platform did not say. */
	public static @Nullable BlockPos source(BlockPos pos, @Nullable Orientation orientation) {
		return orientation == null ? null : pos.relative(orientation.getFront().getOpposite());
	}

	/** Replacement for {@code fromPos.equals(candidate)}: false only when the source is known to be elsewhere. */
	public static boolean mayBeFrom(BlockPos pos, @Nullable Orientation orientation, BlockPos candidate) {
		BlockPos source = source(pos, orientation);
		return source == null || source.equals(candidate);
	}
}
