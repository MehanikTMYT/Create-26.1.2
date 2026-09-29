package com.simibubi.create.content.contraptions.minecart;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A rail block that reacts to a minecart moving along it.
 *
 * <p>PORT(26.1): NeoForge removed {@code IBaseRailBlockExtension#onMinecartPass}. Create restores the call from
 * {@code AbstractMinecartMixin}, at the start of the cart's per-tick rail movement, where NeoForge used to make it.
 * It only runs on the server, as rail movement does.
 */
public interface MinecartPassHandler {

	void onMinecartPass(BlockState state, ServerLevel level, BlockPos pos, AbstractMinecart cart);
}
