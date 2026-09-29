package com.simibubi.create.content.trains.track;

import org.joml.Matrix4f;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The little marker Create draws on a piece of track to show what a station, signal or observer is
 * pointing at.
 *
 * Choosing it reads the world: which track block is there, which way it runs, and where along a curve
 * the target sits. All of that happens once, during extraction, and what comes out is a model, the
 * matrix that places it on the track, and the light at that spot.
 */
public class TrackOverlayRenderState {

	public boolean present;

	/** The marker model the track block chose for this overlay type. */
	public PartialModel partial;

	/** The track's own state, which the buffer is cut from. */
	public BlockState trackState = Blocks.AIR.defaultBlockState();

	/** Where the marker sits, relative to the track block's origin. */
	public final Matrix4f transform = new Matrix4f();

	public int light;

	public float scale = 1;

	public void clear() {
		present = false;
		partial = null;
	}
}
