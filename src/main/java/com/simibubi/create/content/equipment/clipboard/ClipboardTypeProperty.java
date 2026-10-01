package com.simibubi.create.content.equipment.clipboard;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.clipboard.ClipboardOverrides.ClipboardType;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * {@code create:clipboard_type} - the clipboard's {@link ClipboardType} for a {@code minecraft:select} item model.
 *
 * <p>PORT(26.1): replaces the {@code ItemProperties} predicate. The type lives inside Create's
 * {@code CLIPBOARD_CONTENT} component, which no vanilla select property can read, hence a custom property.
 */
public record ClipboardTypeProperty() implements SelectItemModelProperty<ClipboardType> {
	public static final ClipboardTypeProperty INSTANCE = new ClipboardTypeProperty();
	public static final SelectItemModelProperty.Type<ClipboardTypeProperty, ClipboardType> TYPE =
		SelectItemModelProperty.Type.create(MapCodec.unit(INSTANCE), ClipboardType.CODEC);

	@Override
	public @Nullable ClipboardType get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed,
		ItemDisplayContext displayContext) {
		return stack.getOrDefault(AllDataComponents.CLIPBOARD_CONTENT, ClipboardContent.EMPTY)
			.type();
	}

	@Override
	public Codec<ClipboardType> valueCodec() {
		return ClipboardType.CODEC;
	}

	@Override
	public SelectItemModelProperty.Type<ClipboardTypeProperty, ClipboardType> type() {
		return TYPE;
	}
}
