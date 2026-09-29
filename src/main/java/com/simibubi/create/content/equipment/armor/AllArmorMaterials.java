package com.simibubi.create.content.equipment.armor;

import java.util.EnumMap;
import java.util.Map;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.AllTags.AllItemTags;
import com.simibubi.create.Create;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.bus.api.IEventBus;

import org.jetbrains.annotations.ApiStatus.Internal;

/**
 * PORT(26.1): {@code ArmorMaterial} is a plain record and no longer a registry entry. The values are the 1.21.1
 * ones: defense per piece (helmet, chestplate, leggings, boots, body), enchantability, sounds, and the durability
 * multiplier the items used to pass to {@code .durability(Type.X.getDurability(n))}. The repair ingredient became a
 * tag; how the armor renders is named by an equipment asset ({@code assets/create/equipment/<name>.json}), while the
 * textures themselves stay where 1.21.1 kept them (see {@link BaseArmorItem.ArmorTextures}).
 */
public class AllArmorMaterials {

	public static final ArmorMaterial COPPER = create("copper_diving", 7, new int[] { 2, 4, 3, 1, 4 }, 7,
		AllSoundEvents.COPPER_ARMOR_EQUIP.getMainEventHolder(), 0.0F, 0.0F, ItemTags.REPAIRS_COPPER_ARMOR);

	public static final ArmorMaterial CARDBOARD = create("cardboard", 4, new int[] { 1, 1, 1, 1, 2 }, 4,
		SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, AllItemTags.REPAIRS_CARDBOARD_ARMOR.tag);

	private static ArmorMaterial create(String assetName, int durability, int[] defense, int enchantmentValue,
		Holder<SoundEvent> equipSound, float toughness, float knockbackResistance, TagKey<Item> repairIngredient) {
		Map<ArmorType, Integer> defenseMap = new EnumMap<>(ArmorType.class);
		ArmorType[] order = { ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS, ArmorType.BODY };
		for (int i = 0; i < order.length; i++)
			defenseMap.put(order[i], defense[i]);
		ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, Create.asResource(assetName));
		return new ArmorMaterial(durability, defenseMap, enchantmentValue, equipSound, toughness, knockbackResistance,
			repairIngredient, asset);
	}

	/** Kept for Create's registration sequence; there is no armor material registry any more. */
	@Internal
	public static void register(IEventBus eventBus) {
	}
}
