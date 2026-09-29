package com.simibubi.create.foundation.utility;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.phys.Vec3;

/**
 * An interpolation handler that drops position updates from the server.
 *
 * <p>PORT(26.1): entities that computed their own client position (contraptions driven by a bearing/gantry) used to
 * override {@code lerpTo} with an empty body. Position packets now go through the final
 * {@code Entity#moveOrInterpolateTo}, which hands them to {@code getInterpolation()}; returning this handler keeps them
 * ignored. It never has an active interpolation, so nothing else changes.
 */
public class IgnoredInterpolation extends InterpolationHandler {

	public IgnoredInterpolation(Entity entity) {
		super(entity);
	}

	@Override
	public void interpolateTo(Vec3 position, float yRot, float xRot) {
	}
}
