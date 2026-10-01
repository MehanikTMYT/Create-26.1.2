package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.data.CreateItemModelProvider;
import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Item models for Create armor that accepts trims.
 *
 * <p>PORT(26.1): trims are no longer item-model overrides keyed by a numeric predicate. Vanilla's
 * {@code generateTrimmableItem} writes one model per trim material and a {@code minecraft:trim_material} select
 * over them, which is what this delegates to. Overlay textures keep their 1.21.1 names
 * ({@code <prefix>_<material>}, with vanilla's {@code _darker} variants for matching materials): cardboard uses
 * Create's own {@code trims/items/card_<slot>_trim} patterns, everything else vanilla's.
 */
public class TrimmableArmorModelGenerator {

	public static <T extends BaseArmorItem> void generate(DataGenContext<Item, T> c, CreateItemModelProvider p) {
		T item = c.get();
		String slot = item.getType()
			.getName();
		Identifier trimPrefix = item.getMaterial() == AllArmorMaterials.CARDBOARD
			? Create.asResource("trims/items/card_" + slot + "_trim")
			: Identifier.withDefaultNamespace("trims/items/" + slot + "_trim");
		p.generateTrimmableItem(item, item.getMaterial()
			.assetId(), trimPrefix, false);
	}
}
