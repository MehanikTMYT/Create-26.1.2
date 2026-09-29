package com.simibubi.create.foundation.capability;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Block capability lookups, across the 26.1 resource-handler change.
 *
 * NeoForge 26.1 replaced the handler types behind the item and fluid block capabilities:
 * {@code Capabilities.ItemHandler.BLOCK} became {@code Capabilities.Item.BLOCK} and now yields a
 * {@code ResourceHandler<ItemResource>} instead of an {@code IItemHandler}. That is a different API, not
 * a renamed one - indices instead of slots, longs instead of ints, and insert/extract returning what was
 * moved rather than what was left.
 *
 * Create's transfer logic is written against the legacy handlers, and NeoForge ships the bridge for
 * exactly this situation: {@code IItemHandler.of} and {@code IFluidHandler.of} are documented as
 * migration aids for "code that is written against IItemHandler but receives a ResourceHandler". This
 * class is the single place Create crosses that boundary, so the eventual move to ResourceHandler is one
 * file's worth of decisions rather than eighty-eight.
 *
 * <p><b>Known limit, carried deliberately.</b> NeoForge documents that the wrappers open a new root
 * transaction per operation, so they must not be used from inside a transactional context. Create's
 * transfer code does not currently run inside {@code ResourceHandler#insert}, so the constraint holds
 * today - but it is a real constraint, not a formality, and it is the reason this bridge is a stopgap
 * rather than the destination.
 */
public final class CreateCapabilities {

	private CreateCapabilities() {
	}

	public static @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
		ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
		return handler == null ? null : IItemHandler.of(handler);
	}

	public static @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		ResourceHandler<ItemResource> handler =
			level.getCapability(Capabilities.Item.BLOCK, pos, state, blockEntity, side);
		return handler == null ? null : IItemHandler.of(handler);
	}

	public static @Nullable IFluidHandler fluidHandler(Level level, BlockPos pos, @Nullable Direction side) {
		ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
		return handler == null ? null : IFluidHandler.of(handler);
	}

	public static @Nullable IFluidHandler fluidHandler(Level level, BlockPos pos, @Nullable BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		ResourceHandler<FluidResource> handler =
			level.getCapability(Capabilities.Fluid.BLOCK, pos, state, blockEntity, side);
		return handler == null ? null : IFluidHandler.of(handler);
	}
}
