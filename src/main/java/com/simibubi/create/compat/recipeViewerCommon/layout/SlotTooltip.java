package com.simibubi.create.compat.recipeViewerCommon.layout;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Lines added to a slot's tooltip. */
public interface SlotTooltip {
	/** Appended at the end of the tooltip. */
	void add(Component line);

	/** Placed right after the stack's name, before the rest of its tooltip. */
	void insertAfterName(List<Component> lines);

	default void insertAfterName(Component line) {
		insertAfterName(List.of(line));
	}
}
