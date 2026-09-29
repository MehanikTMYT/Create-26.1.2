package com.simibubi.create.content.equipment.tool;

import com.simibubi.create.AllTags.AllItemTags;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ToolMaterial;

/**
 * PORT(26.1): {@code Tier} became the {@link ToolMaterial} record and swords are configured through
 * {@code Item.Properties#sword}. Values are the 1.21.1 ones (uses, speed, damage bonus, enchantability); the repair
 * ingredient is a tag and shares the cardboard armor's.
 */
public final class AllToolMaterials {

	public static final ToolMaterial CARDBOARD =
		new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 0, 1, 2, 1, AllItemTags.REPAIRS_CARDBOARD_ARMOR.tag);

	private AllToolMaterials() {
	}
}
