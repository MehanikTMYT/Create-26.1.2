package com.simibubi.create.foundation.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Block entity data carried by an item stack ({@link DataComponents#BLOCK_ENTITY_DATA}).
 *
 * <p>PORT(26.1): the component changed from {@code CustomData} (a tag whose {@code "id"} entry was written by
 * {@code BlockEntity.addEntityType}) to {@link TypedEntityData}, which carries the block entity type beside the tag.
 * Create's block items edit this data as a tag in a handful of places; this is the one place that knows the
 * component's shape.
 */
public final class BlockEntityItemData {

	private BlockEntityItemData() {
	}

	/** A mutable copy of the stack's block entity tag (without the type id), or an empty tag. */
	public static CompoundTag copy(ItemStack stack) {
		TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
		return data == null ? new CompoundTag() : data.copyTagWithoutId();
	}

	/** Replaces the stack's block entity data. */
	public static void set(ItemStack stack, BlockEntityType<?> type, CompoundTag tag) {
		stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(type, tag));
	}
}
