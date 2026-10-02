package com.simibubi.create.compat.recipeViewerCommon.layout;

/** What a recipe display slot means for lookups (uses / recipes / workstations). */
public enum SlotRole {
	INPUT,
	OUTPUT,
	/** A machine or tool the recipe needs (a workstation-like slot inside the display). */
	CRAFTING_STATION,
	/** Shown only; not part of the recipe's inputs or outputs. */
	RENDER_ONLY
}
