package com.simibubi.create.content.logistics.depot;

import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;

/**
 * One item lying on a depot, a table cloth, an ejector or a station platform.
 *
 * All of those draw through the same routine, which used to read the stack, the camera and the item's
 * baked model in the middle of the draw. Each of those reads is made once during extraction now, and
 * what survives is this: enough to place the item and to stack several copies of it the way the old
 * code did.
 */
public class DepotItemRenderState {

	public final RenderedItem item = new RenderedItem();

	/** Spin around the vertical axis, either the belt's travel angle or a per-slot random one. */
	public int angle;

	/** Seed of the jitter applied to stacked copies, kept so submission reproduces the old sequence. */
	public long randomSeed;

	/** True when a random was used at all; the incoming lane and the output slots differ here. */
	public boolean hasRandom;

	/**
	 * How many values were drawn from that random before the draw began.
	 *
	 * The output slots take their angle from the same random they then jitter with, so submission has to
	 * start from the same point in the sequence rather than from the seed.
	 */
	public int randomSkips;

	/** How many extra copies to stack, from the stack size. */
	public int stackCount;

	/** The item stands up of its own accord - a sword, a banner. */
	public boolean upright;

	public boolean isPackage;

	/** The caller wants flat items stood up anyway. */
	public boolean alwaysUpright;

	/** Yaw that turns an upright item to face the camera, taken from the frame's camera position. */
	public float uprightYRot;

	public void clear() {
		item.clear();
		angle = 0;
		randomSeed = 0;
		hasRandom = false;
		randomSkips = 0;
		stackCount = 0;
		upright = false;
		isPackage = false;
		alwaysUpright = false;
		uprightYRot = 0;
	}
}
