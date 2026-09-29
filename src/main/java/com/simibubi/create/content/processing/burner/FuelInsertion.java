package com.simibubi.create.content.processing.burner;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/**
 * The outcome of offering fuel to a blaze burner: whether it was taken, and what is handed back.
 * <p>
 * 26.1.2 removed {@code InteractionResultHolder}, which used to carry a result and a stack together. Most of Create's
 * uses of it passed back the very stack they were given and collapse to a plain {@link InteractionResult}; this one
 * does not — a bucket becomes an empty bucket, and the caller has to put that somewhere.
 * <p>
 * So the pair survives as a named domain type rather than as a generic holder. That is the difference between
 * expressing a concept this code actually has and re-creating a platform API the platform deliberately dropped.
 */
public record FuelInsertion(InteractionResult result, ItemStack leftover) {

    public static FuelInsertion refused() {
        return new FuelInsertion(InteractionResult.FAIL, ItemStack.EMPTY);
    }

    public static FuelInsertion accepted(ItemStack leftover) {
        return new FuelInsertion(InteractionResult.SUCCESS, leftover);
    }

    public static FuelInsertion accepted() {
        return accepted(ItemStack.EMPTY);
    }

    public boolean wasAccepted() {
        return result.consumesAction();
    }
}
