package com.simibubi.create.compat.recipeViewerCommon.layout;

import java.util.Optional;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** What a slot currently displays (a slot with several options cycles through them). */
public interface SlotView {
	Optional<ItemStack> getDisplayedItem();

	Optional<FluidStack> getDisplayedFluid();
}
