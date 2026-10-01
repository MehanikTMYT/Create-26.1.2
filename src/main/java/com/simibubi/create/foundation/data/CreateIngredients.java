package com.simibubi.create.foundation.data;

import java.util.Optional;

import com.tterrag.registrate.util.DataIngredient;

import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Tag ingredients across the 26.1 {@code HolderSet} change.
 *
 * <p>PORT(26.1): {@code Ingredient.of(TagKey)} and Registrate's {@code CreateIngredients.tag(TagKey)} now require a
 * {@link HolderSet.Named}. Create builds tag ingredients in two places: recipe datagen, which runs before any tags
 * are bound, and a few runtime paths, which run after. With bound tags this returns the registry's real named set;
 * without them (datagen) it returns an unbound named set owned by the item registry, which serializes to the same
 * {@code "#namespace:tag"} reference the 1.21.1 generators wrote and is never asked for its contents.
 */
public final class CreateIngredients {

	private CreateIngredients() {
	}

	public static HolderSet.Named<Item> named(TagKey<Item> tag) {
		return named(BuiltInRegistries.ITEM, tag);
	}

	/** The same, for any static registry (e.g. fluid tags in processing recipes). */
	@SuppressWarnings("deprecation")
	public static <T> HolderSet.Named<T> named(Registry<T> registry, TagKey<T> tag) {
		Optional<HolderSet.Named<T>> bound;
		try {
			bound = registry.get(tag);
		} catch (IllegalStateException tagsNotBound) {
			bound = Optional.empty();
		}
		return bound.orElseGet(() -> HolderSet.emptyNamed(registry, tag));
	}

	public static Ingredient of(TagKey<Item> tag) {
		return Ingredient.of(named(tag));
	}

	public static DataIngredient tag(TagKey<Item> tag) {
		return DataIngredient.tag(named(tag));
	}
}
