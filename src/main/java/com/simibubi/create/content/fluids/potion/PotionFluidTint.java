package com.simibubi.create.content.fluids.potion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.FluidState;

import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Client-only tint of the potion fluid.
 *
 * <p>PORT(26.1): was {@code PotionFluid.TINT_SOURCE}; a static field of a client type in the fluid class made
 * {@code AllFluids} fail to initialize on a dedicated server. Only referenced from the fluid model supplier.
 */
public final class PotionFluidTint {
	private PotionFluidTint() {
	}

	public static final FluidTintSource TINT_SOURCE = new FluidTintSource() {
		@Override
		public int color(FluidState state) {
			return 0xffffffff;
		}

		@Override
		public int colorAsStack(FluidStack stack) {
			return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor() | 0xff000000;
		}
	};
}
