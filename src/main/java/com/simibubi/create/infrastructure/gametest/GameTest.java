package com.simibubi.create.infrastructure.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares one Create game test, and carries the metadata the 26.1.2 registry needs.
 *
 * Minecraft 26.1.2 removed {@code net.minecraft.gametest.framework.GameTest} along with {@code TestFunction}
 * and {@code GameTestGenerator}: tests are now registry entries, a {@link net.minecraft.gametest.framework.TestData}
 * paired with a {@code Consumer<GameTestHelper>}. The metadata itself did not go anywhere, so Create keeps
 * declaring it where it is readable - next to the test - and {@link CreateTestFunction} turns each
 * declaration into a real {@code TestData} at registration time.
 *
 * This is not an annotation that exists so old code compiles. Nothing reads it for its own sake: every
 * member below is copied into the registry entry, and a test that is never registered never runs.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface GameTest {

	/**
	 * How long the test may run before it is failed as timed out.
	 *
	 * <p>The default is the one value in this migration that could not be proven from the sources
	 * available here: the removed vanilla annotation defaulted to 100 ticks, and 26.1.2 defines no
	 * default at all - {@code TestData}'s codec makes {@code max_ticks} mandatory. 100 is therefore the
	 * value the 28 tests that omit it have always run with, carried forward deliberately rather than
	 * silently reinvented.
	 */
	int timeoutTicks() default 100;

	/** The structure to load, resolved under {@code gametest/<group path>/} in the group's namespace. */
	String template();

	/** Quarter turns applied to the structure before the test runs. */
	int rotationSteps() default 0;

	/** Ticks to let the structure settle before the test function is called. */
	int setupTicks() default 0;

	/** Whether a failure of this test fails the run. */
	boolean required() default true;

	/** Test environment; empty means the vanilla default environment. */
	String batch() default "";

	/** How many times the test may be attempted. */
	int attempts() default 1;

	/** How many of those attempts must succeed. */
	int requiredSuccesses() default 1;
}
