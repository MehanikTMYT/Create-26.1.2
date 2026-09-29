package com.simibubi.create.foundation.animation;

import org.jetbrains.annotations.Nullable;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.level.wrapper.WrappedClientLevel;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.createmod.ponder.impl.client.gui.PonderUI;
import net.minecraft.world.level.LevelAccessor;

/**
 * Animation time that knows which level it is being asked about.
 *
 * Catnip's {@link AnimationTickHolder} counts client ticks and nothing else. That is the right answer in
 * the world, and the wrong one inside a Ponder scene, where time belongs to the scene and not to the
 * game: a scene that is paused, rewound or scrubbed would otherwise show machines spinning along with
 * the world outside it. Catnip cannot make this distinction itself - the Ponder classes sit in a module
 * that depends on Catnip rather than the other way round - so the level-aware half of the old API lives
 * here, on the Create side, where both are in reach.
 *
 * A wrapped client level defers to whatever it wraps, so a schematic or contraption level rendering a
 * Ponder scene still reads scene time.
 */
public class AnimationTime {

	public static int getTicks(@Nullable LevelAccessor level) {
		if (level instanceof WrappedClientLevel wrapped)
			return getTicks(wrapped.getWrappedLevel());
		if (level instanceof PonderLevel)
			return PonderUI.ponderTicks;
		return AnimationTickHolder.getTicks();
	}

	public static float getPartialTicks(@Nullable LevelAccessor level) {
		if (level instanceof PonderLevel)
			return PonderUI.getPartialTicks();
		return AnimationTickHolder.getPartialTicks();
	}

	public static float getRenderTime(@Nullable LevelAccessor level) {
		return getTicks(level) + getPartialTicks(level);
	}
}
