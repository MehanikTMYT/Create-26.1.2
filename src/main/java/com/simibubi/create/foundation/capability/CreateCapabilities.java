package com.simibubi.create.foundation.capability;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.FluidResourceHandlerItemAdapter;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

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

	// ---- lookups: capability -> legacy handler -----------------------------------------------------------

	public static @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable Direction side) {
		return legacyItems(level.getCapability(Capabilities.Item.BLOCK, pos, side));
	}

	public static @Nullable IItemHandler itemHandler(Level level, BlockPos pos, @Nullable BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		return legacyItems(level.getCapability(Capabilities.Item.BLOCK, pos, state, blockEntity, side));
	}

	public static @Nullable IFluidHandler fluidHandler(Level level, BlockPos pos, @Nullable Direction side) {
		return legacyFluids(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
	}

	public static @Nullable IFluidHandler fluidHandler(Level level, BlockPos pos, @Nullable BlockState state,
		@Nullable BlockEntity blockEntity, @Nullable Direction side) {
		return legacyFluids(level.getCapability(Capabilities.Fluid.BLOCK, pos, state, blockEntity, side));
	}

	/**
	 * The fluid handler of an item stack, replacing {@code stack.getCapability(Capabilities.FluidHandler.ITEM)}.
	 *
	 * <p>The 26.1 item capability operates on an {@link ItemAccess}. The access used here is a private one-slot
	 * inventory holding a copy of {@code stack}, so - as with the legacy item handlers - the passed stack is not
	 * mutated and the result of a fill/drain (including container swaps such as bucket to water bucket) is read
	 * from {@link IFluidHandlerItem#getContainer()}.
	 */
	public static @Nullable IFluidHandlerItem fluidHandler(ItemStack stack) {
		if (stack.isEmpty())
			return null;
		ItemStacksResourceHandler slot = new ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, stack.copy()));
		ItemAccess access = ItemAccess.forHandlerIndex(slot, 0);
		ResourceHandler<FluidResource> handler = access.getCapability(Capabilities.Fluid.ITEM);
		return handler == null ? null : new FluidResourceHandlerItemAdapter(handler, access);
	}

	// ---- registrations: legacy handler -> capability ------------------------------------------------------

	/** Wraps a Create inventory for {@code Capabilities.Item.BLOCK} providers. {@code null} stays {@code null}. */
	public static @Nullable ResourceHandler<ItemResource> items(@Nullable IItemHandler handler) {
		return handler == null ? null : new LegacyItemResourceHandler(handler);
	}

	/** Wraps a Create tank for {@code Capabilities.Fluid.BLOCK} providers. {@code null} stays {@code null}. */
	public static @Nullable ResourceHandler<FluidResource> fluids(@Nullable IFluidHandler handler) {
		return handler == null ? null : new LegacyFluidResourceHandler(handler);
	}

	// ---- conversions ------------------------------------------------------------------------------------

	/**
	 * A Create handler that went through {@link #items} comes back as itself, so identity and {@code instanceof}
	 * checks against Create's own inventories behave as before, and no per-operation transaction is opened.
	 */
	public static @Nullable IItemHandler legacyItems(@Nullable ResourceHandler<ItemResource> handler) {
		if (handler == null)
			return null;
		if (handler instanceof LegacyItemResourceHandler legacy)
			return legacy.legacy();
		return IItemHandler.of(handler);
	}

	public static @Nullable IFluidHandler legacyFluids(@Nullable ResourceHandler<FluidResource> handler) {
		if (handler == null)
			return null;
		if (handler instanceof LegacyFluidResourceHandler legacy)
			return legacy.legacy();
		return IFluidHandler.of(handler);
	}
}
