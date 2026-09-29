package com.simibubi.create.foundation.block;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

/**
 * PORT(26.1): {@code getCloneItemStack} no longer receives the pick {@link HitResult} (pick-block is resolved on the
 * server from a block position). Blocks whose picked item depends on the clicked face recompute the player's hit
 * the same way the client did: a ray along the look vector, limited to the block interaction range.
 */
public final class PickTarget {

	private PickTarget() {
	}

	public static HitResult of(Player player) {
		return player.pick(player.blockInteractionRange(), 1.0F, false);
	}
}
