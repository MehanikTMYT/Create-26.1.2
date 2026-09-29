package com.simibubi.create.foundation.blockEntity.renderer;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxes;

import net.minecraft.network.chat.Component;

/**
 * What every {@link SmartBlockEntityRenderer} carries out of extraction.
 *
 * Smart block entities are the ones with behaviours attached, and two of those behaviours draw: the
 * filter slots and the redstone link frequency slots. Deciding which of them are visible means walking
 * the behaviour list, which is a block entity read, so the walk happens during extraction and the
 * resulting slots are parked here.
 *
 * The slot list is pooled rather than rebuilt. Extraction runs once per block entity per frame, and the
 * same state object comes back each time, so reusing the entries keeps a per-frame allocation off the
 * path for what is usually an empty or one-element list.
 */
public class SmartBlockEntityRenderState extends CreateBlockEntityRenderState {

	/** The filter and link slots this block shows. */
	public final ValueBoxes valueBoxes = new ValueBoxes();

	/** Name shown while the player looks at this block, or null when nothing should be shown. */
	public @Nullable Component nameplate;

	/** Height the nameplate floats at, in blocks above the block's origin. */
	public float nameplateYOffset;

	/** Text-background tint, snapshot from the client's options when the frame was extracted. */
	public int nameplateBackgroundColor;

}
