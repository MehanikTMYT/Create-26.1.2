package com.simibubi.create.infrastructure.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.simibubi.create.Create;
import com.simibubi.create.infrastructure.gametest.CreateTestFunction.Discovered;
import com.simibubi.create.infrastructure.gametest.tests.TestContraptions;
import com.simibubi.create.infrastructure.gametest.tests.TestFluids;
import com.simibubi.create.infrastructure.gametest.tests.TestItems;
import com.simibubi.create.infrastructure.gametest.tests.TestMisc;
import com.simibubi.create.infrastructure.gametest.tests.TestProcessing;
import com.simibubi.create.infrastructure.gametest.tests.TestRegressions;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestEnvironments;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers Create's game tests against the 26.1.2 registries.
 *
 * Two registrations are needed where one used to be. The body of each test becomes a
 * {@code Consumer<GameTestHelper>} in {@code TEST_FUNCTION}, which is an ordinary built-in registry and
 * so goes through a {@link DeferredRegister}. The runnable test itself is a {@code GameTestInstance} in
 * {@code TEST_INSTANCE}, a datapack registry, which NeoForge lets code contribute to through
 * {@link RegisterGameTestsEvent}. Create's tests are defined in Java rather than in data, so they are
 * registered from Java; no test-instance JSON is generated and no structure is renamed.
 */
// The bus is inferred from the event type in 26.1: RegisterGameTestsEvent is an IModBusEvent.
@EventBusSubscriber
public class CreateGameTests {

	private static final Class<?>[] testHolders = {
		TestContraptions.class,
		TestFluids.class,
		TestItems.class,
		TestMisc.class,
		TestProcessing.class,
		TestRegressions.class
	};

	private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
		DeferredRegister.create(Registries.TEST_FUNCTION, Create.ID);

	/** Discovered once: both registrations below have to agree on ids, metadata and ordering. */
	private static final List<Discovered> DISCOVERED = CreateTestFunction.discover(testHolders);

	private static final Map<Identifier, ResourceKey<Consumer<GameTestHelper>>> FUNCTION_KEYS = new HashMap<>();

	public static void register(IEventBus modEventBus) {
		for (Discovered test : DISCOVERED) {
			FUNCTION_KEYS.put(test.id(), ResourceKey.create(Registries.TEST_FUNCTION, test.id()));
			TEST_FUNCTIONS.register(test.id()
				.getPath(), () -> test.function());
		}
		TEST_FUNCTIONS.register(modEventBus);
	}

	@SubscribeEvent
	public static void registerTests(RegisterGameTestsEvent event) {
		// One environment per distinct name, registered once. Registering the same identifier per test
		// would be a duplicate registration, and every Create test currently asks for the default one.
		// PORT(26.1): vanilla's bootstrap already registers minecraft:default (an empty AllOf) and the event offers
		// no lookup for it, so tests without an environment get create:default - the same empty definition.
		Map<Identifier, Holder<TestEnvironmentDefinition<?>>> environments = new HashMap<>();

		for (Discovered test : DISCOVERED) {
			TestData<Holder<TestEnvironmentDefinition<?>>> data = test.data()
				.map(name -> environments.computeIfAbsent(
					name == null ? Create.asResource(GameTestEnvironments.DEFAULT_KEY.identifier()
						.getPath()) : name,
					id -> event.registerEnvironment(id, new TestEnvironmentDefinition.AllOf(List.of()))));
			event.registerTest(test.id(), new FunctionGameTestInstance(FUNCTION_KEYS.get(test.id()), data));
		}
	}
}
