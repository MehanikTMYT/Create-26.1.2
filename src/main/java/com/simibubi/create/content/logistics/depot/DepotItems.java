package com.simibubi.create.content.logistics.depot;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a depot-like surface is holding, as a piece any render state can own.
 *
 * Deliberately not a render state of its own. A station is a plain block entity, an ejector is a kinetic
 * one, and Java lets a state extend only one of those - so the shared part is a field the three of them
 * hold rather than a class they all inherit.
 *
 * Two groups end up here: items still travelling in from a belt, which carry a lane offset, and items
 * sitting in the processing output slots, which are laid out in a ring.
 */
public class DepotItems {

	/** One item plus where on the surface it sits. */
	public static class Placed {
		public final DepotItemRenderState item = new DepotItemRenderState();

		/** Seed for the small anti-z-fighting offset the old code applied per item. */
		public int nudgeSeed;

		/** Lane offset for an item still arriving from a belt. */
		public double offsetX;
		public double offsetZ;

		/** Index in the output ring, or -1 for an arriving item. */
		public int slotIndex = -1;
	}

	private final List<Placed> placed = new ArrayList<>();
	private int activePlaced;

	public void clear() {
		activePlaced = 0;
	}

	/** Hands out the next slot to fill, growing the pool only when a frame needs more than before. */
	public Placed next() {
		if (activePlaced == placed.size())
			placed.add(new Placed());
		Placed next = placed.get(activePlaced++);
		next.item.clear();
		next.nudgeSeed = 0;
		next.offsetX = 0;
		next.offsetZ = 0;
		next.slotIndex = -1;
		return next;
	}

	public List<Placed> active() {
		return placed.subList(0, activePlaced);
	}

	public boolean isEmpty() {
		return activePlaced == 0;
	}
}
