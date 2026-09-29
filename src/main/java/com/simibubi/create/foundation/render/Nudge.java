package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.world.phys.Vec3;

/**
 * The sub-pixel offset that stops identical blocks from z-fighting each other.
 *
 * Catnip 26.1 dropped {@code SuperByteBuffer.nudge(int)} and {@code TransformStack.nudge(int)}; the
 * concept did not survive the move to the new transform types. Rather than guess at a replacement, the
 * algorithm is taken verbatim from the one place in Create that still spells it out - {@code PackageVisual},
 * which computes the same offset inline for Flywheel instances and is untouched by the removal. The
 * reference port lands on exactly these constants too, which is the second witness.
 *
 * Keeping it here rather than adding it back to Catnip follows the Round 47 boundary: a shared dependency
 * does not gain API for one consumer. Create is the only caller.
 *
 * The offset is deterministic in the seed and tiny - at most 0.002 blocks on each axis - which is the
 * whole point: stable per object, invisible to the eye, enough to break a depth tie.
 */
public final class Nudge {

	private Nudge() {
	}

	/** The offset for a seed. Same seed, same offset, for the lifetime of the world. */
	public static Vec3 offset(int seed) {
		long randomBits = (long) seed * 31L * 493286711L;
		randomBits = randomBits * randomBits * 4392167121L + randomBits * 98761L;
		return new Vec3(component(randomBits, 16), component(randomBits, 20), component(randomBits, 24));
	}

	private static double component(long randomBits, int shift) {
		return (((float) (randomBits >> shift & 7L) + 0.5F) / 8.0F - 0.5F) * 0.004F;
	}

	/** Applies the offset to a live transform stack. */
	public static void apply(PoseStack ms, int seed) {
		Vec3 offset = offset(seed);
		ms.translate(offset.x, offset.y, offset.z);
	}

	/**
	 * Applies the offset to a pose snapshot.
	 *
	 * This is the form the submission pipeline needs: a block-entity renderer is handed a
	 * {@link PoseStack.Pose}, not the stack it came from.
	 */
	public static void apply(PoseStack.Pose pose, int seed) {
		Vec3 offset = offset(seed);
		pose.translate((float) offset.x, (float) offset.y, (float) offset.z);
	}
}
