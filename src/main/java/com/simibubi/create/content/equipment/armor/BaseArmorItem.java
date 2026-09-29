package com.simibubi.create.content.equipment.armor;

import java.util.Locale;

import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Create's armor pieces.
 *
 * <p>PORT(26.1): {@code ArmorItem} was removed; armor is an ordinary item whose properties carry the equippable,
 * attribute, enchantable and repairable components ({@link Item.Properties#humanoidArmor}). The per-item texture
 * override moved from {@code Item#getArmorTexture} to {@link IClientItemExtensions#getArmorTexture}, implemented by
 * {@link ArmorTextures} with the same 1.21.1 texture paths.
 */
public class BaseArmorItem extends Item {
	protected final Identifier textureLoc;
	protected final ArmorType type;
	protected final ArmorMaterial material;

	public BaseArmorItem(ArmorMaterial armorMaterial, ArmorType type, Properties properties, Identifier textureLoc) {
		super(properties.humanoidArmor(armorMaterial, type)
			.stacksTo(1));
		this.textureLoc = textureLoc;
		this.type = type;
		this.material = armorMaterial;
	}

	public ArmorType getType() {
		return type;
	}

	public ArmorMaterial getMaterial() {
		return material;
	}

	public EquipmentSlot getEquipmentSlot() {
		return type.getSlot();
	}

	/** The 1.21.1 texture: {@code <ns>:textures/models/armor/<name>_layer_<1|2>.png}, layer 2 for leggings. */
	public Identifier getArmorTexture(boolean leggings) {
		return Identifier.parse(String.format(Locale.ROOT, "%s:textures/models/armor/%s_layer_%d.png",
			textureLoc.getNamespace(), textureLoc.getPath(), leggings ? 2 : 1));
	}

	/** Client extension that renders Create armor with its own textures. Register on every armor item. */
	public static class ArmorTextures implements IClientItemExtensions {
		@Override
		public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
			EquipmentClientInfo.Layer layer, Identifier _default) {
			if (stack.getItem() instanceof BaseArmorItem armor)
				return armor.getArmorTexture(type == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS);
			return _default;
		}
	}
}
