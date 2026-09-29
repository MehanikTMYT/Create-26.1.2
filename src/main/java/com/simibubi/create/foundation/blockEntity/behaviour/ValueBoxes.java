package com.simibubi.create.foundation.blockEntity.behaviour;

import java.util.ArrayList;
import java.util.List;

/**
 * The filter and frequency slots a block is showing, as a piece any render state can own.
 *
 * Most blocks with slots are smart block entities and inherit them, but not all: a saw and a deployer
 * both show filters while sitting on the plain safe renderer, so the pool is a field they hold rather
 * than a class they extend.
 *
 * Pooled rather than rebuilt - the same state object comes back every frame, and a block's slot count
 * rarely changes, so the entries are reused.
 */
public class ValueBoxes {

	private final List<ValueBoxRenderState> boxes = new ArrayList<>();
	private int active;

	public void clear() {
		active = 0;
	}

	/** Hands out the next slot to fill, growing the pool only when a frame needs more than before. */
	public ValueBoxRenderState next() {
		if (active == boxes.size())
			boxes.add(new ValueBoxRenderState());
		return boxes.get(active++);
	}

	/** The slots extraction actually filled this frame - never the whole pool. */
	public List<ValueBoxRenderState> active() {
		return boxes.subList(0, active);
	}
}
