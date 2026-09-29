package com.simibubi.create.content.processing.recipe;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.simibubi.create.foundation.utility.ValueIo;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.items.ItemStackHandler;

public class ProcessingInventory extends ItemStackHandler {
	public float remainingTime;
	public float recipeDuration;
	public boolean appliedRecipe;
	public Consumer<ItemStack> callback;
	private boolean limit;

	public ProcessingInventory(Consumer<ItemStack> callback) {
		super(32);
		this.callback = callback;
	}

	public ProcessingInventory withSlotLimit(boolean limit) {
		this.limit = limit;
		return this;
	}

	@Override
	public int getSlotLimit(int slot) {
		return !limit ? super.getSlotLimit(slot) : 1;
	}

	public void clear() {
		for (int i = 0; i < getSlots(); i++)
			setStackInSlot(i, ItemStack.EMPTY);
		remainingTime = 0;
		recipeDuration = 0;
		appliedRecipe = false;
	}

	public boolean isEmpty() {
		for (int i = 0; i < getSlots(); i++)
			if (!getStackInSlot(i).isEmpty())
				return false;
		return true;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		ItemStack insertItem = super.insertItem(slot, stack, simulate);
		if (slot == 0 && !(insertItem.getCount() == stack.getCount() && ItemStack.isSameItem(insertItem, stack)))
			callback.accept(getStackInSlot(slot));
		return insertItem;
	}

	@Override
	public void serialize(ValueOutput output) {
		super.serialize(output);
		output.putFloat("ProcessingTime", remainingTime);
		output.putFloat("RecipeTime", recipeDuration);
		output.putBoolean("AppliedRecipe", appliedRecipe);
	}

	@Override
	public void deserialize(ValueInput input) {
		remainingTime = input.getFloatOr("ProcessingTime", 0.0F);
		recipeDuration = input.getFloatOr("RecipeTime", 0.0F);
		appliedRecipe = input.getBooleanOr("AppliedRecipe", false);
		super.deserialize(input);
		if (isEmpty())
			appliedRecipe = false;
	}

	// PORT(26.1): ItemStackHandler is ValueIOSerializable now; these keep the tag-shaped Create API.
	public @NotNull CompoundTag serializeNBT(@NotNull HolderLookup.Provider registries) {
		return ValueIo.write(this, registries);
	}

	public void deserializeNBT(@NotNull HolderLookup.Provider registries, CompoundTag nbt) {
		ValueIo.read(this, registries, nbt);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return slot == 0 && isEmpty();
	}

}
