package com.simibubi.create.foundation.utility;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A player's whole inventory as the 1.21.1 {@code Inventory#save(ListTag)} list.
 *
 * <p>PORT(26.1): {@code Inventory#save/load} now cover the 36 main slots only; armour and the off hand moved to
 * the entity's equipment, saved by the entity. Create keeps fake-player inventories (deployers) in its own block
 * entity and contraption data, so it keeps the old list instead: slots 0-35 as before, armour at
 * {@code 100 + slot index}, the off hand at 150. Lists written before 26.1 load unchanged; without this their
 * armour and off-hand entries would be dropped as out-of-range slots.
 */
public final class PlayerInventoryNbt {

	private static final int ARMOR_OFFSET = 100;
	private static final int OFFHAND_SLOT = 150;

	private PlayerInventoryNbt() {
	}

	public static ListTag save(Player player, HolderLookup.Provider registries) {
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		ListTag list = new ListTag();
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getNonEquipmentItems()
			.size(); i++)
			add(list, ops, i, inventory.getNonEquipmentItems()
				.get(i));
		for (EquipmentSlot slot : EquipmentSlot.values())
			if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR)
				add(list, ops, ARMOR_OFFSET + slot.getIndex(), player.getItemBySlot(slot));
		add(list, ops, OFFHAND_SLOT, player.getItemBySlot(EquipmentSlot.OFFHAND));
		return list;
	}

	public static void load(Player player, HolderLookup.Provider registries, ListTag list) {
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		Inventory inventory = player.getInventory();
		inventory.getNonEquipmentItems()
			.clear();
		for (Tag tag : list) {
			ItemStackWithSlot entry = ItemStackWithSlot.CODEC.parse(ops, tag)
				.result()
				.orElse(null);
			if (entry == null || entry.stack()
				.isEmpty())
				continue;
			int slot = entry.slot();
			if (slot < inventory.getNonEquipmentItems()
				.size())
				inventory.getNonEquipmentItems()
					.set(slot, entry.stack());
			else if (slot == OFFHAND_SLOT)
				player.setItemSlot(EquipmentSlot.OFFHAND, entry.stack());
			else
				for (EquipmentSlot armor : EquipmentSlot.values())
					if (armor.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && slot == ARMOR_OFFSET + armor.getIndex())
						player.setItemSlot(armor, entry.stack());
		}
	}

	private static void add(ListTag list, RegistryOps<Tag> ops, int slot, ItemStack stack) {
		if (stack.isEmpty())
			return;
		ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(slot, stack))
			.result()
			.ifPresent(list::add);
	}
}
