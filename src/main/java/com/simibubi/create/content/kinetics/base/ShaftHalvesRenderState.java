package com.simibubi.create.content.kinetics.base;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;

/**
 * For the kinetic blocks that show a shaft stub on several sides at once.
 *
 * Gearboxes and split shafts both do this, and both give each stub its own angle - a gearbox reverses
 * some of them depending on where its power comes from, a split shaft scales them by its gear ratio. The
 * angles have to be worked out from the block entity, so the finished list travels here.
 *
 * The list is pooled: the same state object comes back every frame, and a gearbox always emits the same
 * four or five stubs, so reusing the entries keeps the per-frame allocation off the path.
 */
public class ShaftHalvesRenderState extends KineticBlockEntityRenderState {

	public static class Half {
		public Direction direction = Direction.UP;
		public float angle;
	}

	private final List<Half> halves = new ArrayList<>();
	private int activeHalves;

	public void clearHalves() {
		activeHalves = 0;
	}

	public Half nextHalf() {
		if (activeHalves == halves.size())
			halves.add(new Half());
		return halves.get(activeHalves++);
	}

	public List<Half> activeHalves() {
		return halves.subList(0, activeHalves);
	}
}
