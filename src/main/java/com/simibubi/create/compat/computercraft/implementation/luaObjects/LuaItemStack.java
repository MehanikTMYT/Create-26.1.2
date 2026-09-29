package com.simibubi.create.compat.computercraft.implementation.luaObjects;

import com.simibubi.create.compat.computercraft.implementation.ComputerUtil;
import java.util.Map;

import dan200.computercraft.api.detail.VanillaDetailRegistries;
import net.minecraft.world.item.ItemStack;

public class LuaItemStack implements LuaComparable {
	private final ItemStack stack;

	public LuaItemStack(ItemStack stack) {
		this.stack = stack;
	}

	@Override
	public Map<?, ?> getTableRepresentation() {
		return ComputerUtil.itemDetails(stack);
	}
}
