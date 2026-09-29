package com.simibubi.create.foundation.utility;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * PORT(26.1): {@code Entity#kill} and {@code Entity#spawnAtLocation} now take the {@link ServerLevel}. Create calls
 * both from code shared by the logical sides. On the server these forward; on the client they keep the 1.21.1
 * outcome - {@code spawnAtLocation} dropped nothing there, and {@code kill} only removed the local entity.
 */
public final class ServerEntityOps {

	private ServerEntityOps() {
	}

	public static void kill(Entity entity) {
		if (entity.level() instanceof ServerLevel level)
			entity.kill(level);
		else
			entity.discard();
	}

	public static @Nullable ItemEntity spawnAtLocation(Entity entity, ItemStack stack) {
		return entity.level() instanceof ServerLevel level ? entity.spawnAtLocation(level, stack) : null;
	}
}
