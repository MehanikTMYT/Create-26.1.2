package com.simibubi.create.infrastructure.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.simibubi.create.Create;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;

/**
 * Turns Create's annotated test methods into 26.1.2 registry entries.
 *
 * The old framework is gone: there is no {@code TestFunction}, no {@code @GameTestGenerator}, and no
 * vanilla {@code @GameTest}. What replaced it is a pair of registries - a {@code Consumer<GameTestHelper>}
 * in {@code TEST_FUNCTION}, and a {@code GameTestInstance} in {@code TEST_INSTANCE} carrying a
 * {@link TestData} with every piece of metadata the annotation used to hold. Nothing was lost in the
 * change, so nothing is lost here either.
 *
 * The reflective discovery Create already had is kept, because Create declares its metadata in Java and
 * generates tests dynamically - the shape the modern registration path fits most closely.
 */
public class CreateTestFunction {

	/** One discovered test: the metadata, the id it registers under, and the body to run. */
	public record Discovered(Identifier id, TestData<Identifier> data, Consumer<GameTestHelper> function,
		String fullName) {
	}

	/**
	 * Discovers every annotated test in the given holder classes.
	 *
	 * Ordering is kept stable and alphabetical, as the old generator did, so that a run's report reads
	 * the same way from one build to the next.
	 */
	public static List<Discovered> discover(Class<?>... classes) {
		List<Discovered> found = new ArrayList<>();
		for (Class<?> owner : classes)
			for (Method method : owner.getDeclaredMethods()) {
				Discovered test = of(method);
				if (test != null)
					found.add(test);
			}
		found.sort(Comparator.comparing(test -> test.id()
			.toString()));
		return found;
	}

	private static Discovered of(Method method) {
		GameTest gt = method.getAnnotation(GameTest.class);
		if (gt == null) // skip non-test methods
			return null;

		Class<?> owner = method.getDeclaringClass();
		GameTestGroup group = owner.getAnnotation(GameTestGroup.class);
		String simpleName = owner.getSimpleName() + '.' + method.getName();
		validateTestMethod(method, gt, owner, group, simpleName);

		// Unchanged from the old resolver: structures still live at
		// data/<namespace>/structure/gametest/<group path>/<template>.nbt, so they are not renamed.
		Identifier structure = Identifier.fromNamespaceAndPath(group.namespace(),
			"gametest/" + group.path() + "/" + gt.template());

		// The test's own id. The old framework used the structure name as the test name because that is
		// what structure blocks were filled with; ids are now separate, so a test is named after the
		// method that defines it and two tests may share one structure.
		Identifier id = Identifier.fromNamespaceAndPath(Create.ID, group.path() + "/"
			+ method.getName()
				.toLowerCase(Locale.ROOT));

		Rotation rotation = StructureUtils.getRotationForRotationSteps(gt.rotationSteps());
		Identifier environment = gt.batch()
			.isEmpty() ? null : Identifier.fromNamespaceAndPath(Create.ID, gt.batch());

		TestData<Identifier> data = new TestData<>(environment, structure, gt.timeoutTicks(), gt.setupTicks(),
			gt.required(), rotation, false, gt.attempts(), gt.requiredSuccesses(), false, 0);

		String fullName = owner.getName() + "." + method.getName();
		return new Discovered(id, data, run(fullName, asConsumer(method)), fullName);
	}

	private static void validateTestMethod(Method method, GameTest gt, Class<?> owner, GameTestGroup group,
		String simpleName) {
		if (gt.template()
			.isEmpty())
			throw new IllegalArgumentException(simpleName + " must provide a template structure");

		if (!Modifier.isStatic(method.getModifiers()))
			throw new IllegalArgumentException(simpleName + " must be static");

		if (method.getReturnType() != void.class)
			throw new IllegalArgumentException(simpleName + " must return void");

		if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != CreateGameTestHelper.class)
			throw new IllegalArgumentException(simpleName + " must take 1 parameter of type CreateGameTestHelper");

		if (group == null)
			throw new IllegalArgumentException(owner.getName() + " must be annotated with @GameTestGroup");
	}

	private static Consumer<GameTestHelper> asConsumer(Method method) {
		return helper -> {
			try {
				method.invoke(null, helper);
			} catch (InvocationTargetException e) {
				// Report the test body's own failure (an assertion or the real exception), not the reflection
				// wrapper - 26.1 reports a wrapped exception only as "Unknown internal error".
				if (e.getCause() instanceof RuntimeException cause)
					throw cause;
				throw new RuntimeException(e.getCause());
			} catch (IllegalAccessException e) {
				throw new RuntimeException(e);
			}
		};
	}

	/** Tags the structure block with the test's identity, then runs the body against Create's helper. */
	public static Consumer<GameTestHelper> run(String fullName, Consumer<GameTestHelper> body) {
		return helper -> {
			if (helper.getLevel()
				.getBlockEntity(helper.absolutePos(BlockPos.ZERO)) instanceof StructureBlockEntity be)
				be.getPersistentData()
					.putString("CreateTestFunction", fullName);
			body.accept(CreateGameTestHelper.of(helper));
		};
	}
}
