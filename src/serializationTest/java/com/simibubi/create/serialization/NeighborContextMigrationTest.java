package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;

/**
 * Round 48: the neighbour-context migration, held in place.
 *
 * 26.1.2 removed the neighbouring BlockPos from the neighborChanged contract. Round 47 inventoried every
 * override and split them into bodies that never used the position (safe to migrate) and bodies that did
 * (not safe, and not migrated). This test pins both halves by name, so neither the migration nor the
 * unresolved remainder can drift silently: a body that moves between the sets has to move here too.
 */
class NeighborContextMigrationTest {

	private static final Path SOURCE_ROOT = Path.of("src/main/java/com/simibubi/create");

	/** Bodies whose old parameter was provably unused, migrated in Round 48 to the Orientation signature. */
	private static final Set<String> MIGRATED = Set.of(
		"content/contraptions/actors/contraptionControls/ContraptionControlsBlock.java",
		"content/contraptions/actors/psi/PortableStorageInterfaceBlock.java",
		"content/contraptions/chassis/StickerBlock.java",
		"content/contraptions/elevator/ElevatorContactBlock.java",
		"content/decoration/slidingDoor/SlidingDoorBlock.java",
		"content/decoration/steamWhistle/WhistleBlock.java",
		"content/equipment/bell/AbstractBellBlock.java",
		"content/kinetics/chainDrive/ChainGearshiftBlock.java",
		"content/kinetics/deployer/DeployerBlock.java",
		"content/kinetics/drill/DrillBlock.java",
		"content/kinetics/fan/EncasedFanBlock.java",
		"content/kinetics/gantry/GantryShaftBlock.java",
		"content/kinetics/mechanicalArm/ArmBlock.java",
		"content/kinetics/transmission/ClutchBlock.java",
		"content/kinetics/transmission/GearshiftBlock.java",
		"content/kinetics/transmission/sequencer/SequencedGearshiftBlock.java",
		"content/logistics/depot/EjectorBlock.java",
		"content/logistics/packagerLink/PackagerLinkBlock.java",
		"content/logistics/redstoneRequester/RedstoneRequesterBlock.java",
		"content/redstone/RoseQuartzLampBlock.java",
		"content/redstone/nixieTube/NixieTubeBlock.java",
		"content/schematics/cannon/SchematicannonBlock.java",
		"content/trains/signal/SignalBlock.java"
	);

	/**
	 * Bodies that genuinely consumed the neighbouring position. Round 48 left these unmigrated because the
	 * platform no longer supplies the information, and inventing it is what this test exists to prevent.
	 * <p>
	 * Recorded decision (cloud session, Registrate/NeoForge 26.1 batch): they are migrated with a
	 * <em>conservative</em> rule rather than an invented position. {@code NeighborUpdate} derives the source only
	 * from a non-null {@link Orientation} (redstone experiments) and otherwise answers "may have been this
	 * neighbour", so every {@code fromPos.equals(x)} filter becomes permissive and the body re-checks the real
	 * world state it always re-checked; fluid pipes consider every side via
	 * {@code FluidPropagator.neighbourChangeMayAffect}. No precision is invented - only filtering is lost, at the
	 * cost of an occasional redundant check. The set stays pinned so the decision remains visible.
	 */
	private static final Set<String> POSITION_DEPENDENT = Set.of(
		"content/contraptions/gantry/GantryCarriageBlock.java",
		"content/contraptions/mounted/CartAssemblerBlock.java",
		"content/contraptions/piston/MechanicalPistonBlock.java",
		"content/fluids/pipes/AxisPipeBlock.java",
		"content/fluids/pipes/EncasedPipeBlock.java",
		"content/fluids/pipes/FluidPipeBlock.java",
		"content/fluids/pipes/SmartFluidPipeBlock.java",
		"content/fluids/pipes/valve/FluidValveBlock.java",
		"content/fluids/pump/PumpBlock.java",
		"content/kinetics/crafter/MechanicalCrafterBlock.java",
		"content/kinetics/crank/HandCrankBlock.java",
		"content/kinetics/fan/NozzleBlock.java",
		"content/kinetics/speedController/SpeedControllerBlock.java",
		"content/logistics/chute/AbstractChuteBlock.java",
		"content/logistics/chute/SmartChuteBlock.java",
		"content/logistics/funnel/AbstractFunnelBlock.java",
		"content/logistics/packager/PackagerBlock.java",
		"content/logistics/tunnel/BeltTunnelBlock.java",
		"content/redstone/displayLink/DisplayLinkBlock.java",
		"content/redstone/link/RedstoneLinkBlock.java",
		"content/redstone/smartObserver/SmartObserverBlock.java"
	);

	@Test
	void platformContractIsTheOrientationShape() throws NoSuchMethodException {
		Method method = BlockBehaviour.class.getDeclaredMethod(
			"neighborChanged", BlockState.class, Level.class, BlockPos.class, Block.class, Orientation.class, boolean.class);
		assertNotNull(method, "26.1.2 neighborChanged contract not found");
		assertEquals(6, method.getParameterCount());
		assertEquals(Orientation.class, method.getParameterTypes()[4],
			"the fifth parameter is the redstone Orientation, not a position");
	}

	@Test
	void orientationCarriesNoPosition() {
		for (Method method : Orientation.class.getMethods()) {
			assertFalse(BlockPos.class.equals(method.getReturnType()),
				"Orientation." + method.getName() + " would make Orientation a position source; it is not");
		}
	}

	@Test
	void levelWeakChangeOverloadAcceptsANullOrientation() throws NoSuchMethodException {
		// ItemVaultBlockEntity mirrors Level's own weak-change propagation, which passes null here.
		Method method = Level.class.getDeclaredMethod(
			"neighborChanged", BlockState.class, BlockPos.class, Block.class, Orientation.class, boolean.class);
		assertEquals(Orientation.class, method.getParameterTypes()[3]);
	}

	@Test
	void everyOverrideIsAccountedFor() {
		Set<String> found = new TreeSet<>(overrides().keySet());
		Set<String> declared = new TreeSet<>();
		declared.addAll(MIGRATED);
		declared.addAll(POSITION_DEPENDENT);
		assertEquals(declared, found, "an override appeared or disappeared without updating this inventory");
	}

	@Test
	void theTwoSetsDoNotOverlap() {
		Set<String> both = new LinkedHashSet<>(MIGRATED);
		both.retainAll(POSITION_DEPENDENT);
		assertTrue(both.isEmpty(), "a body cannot be both migrated and position-dependent: " + both);
		assertEquals(23, MIGRATED.size());
		assertEquals(21, POSITION_DEPENDENT.size());
	}

	@Test
	void migratedBodiesDeclareTheOrientationParameter() {
		for (String file : MIGRATED) {
			String fifth = overrides().get(file);
			assertNotNull(fifth, "missing override in " + file);
			assertTrue(fifth.contains("Orientation"),
				file + " should take an Orientation, got: " + fifth);
			assertFalse(fifth.contains("BlockPos"), file + " still declares a BlockPos");
		}
	}

	@Test
	void positionDependentBodiesUseTheConservativeRule() {
		// See POSITION_DEPENDENT: migrated to the Orientation signature, with the lost position replaced by the
		// conservative NeighborUpdate rule - never by a guessed position.
		for (String file : POSITION_DEPENDENT) {
			String fifth = overrides().get(file);
			assertNotNull(fifth, "missing override in " + file);
			assertTrue(fifth.contains("Orientation"), file + " should take an Orientation, got: " + fifth);
			String body = bodyOf(SOURCE_ROOT.resolve(file));
			assertTrue(body.contains("NeighborUpdate.") || body.contains("neighbourChangeMayAffect(")
					|| body.contains("super.neighborChanged("),
				file + " lost its neighbour filter without going through the recorded conservative rule");
			for (String name : List.of("fromPos", "neighborPos", "neighbourPos", "updatePos"))
				assertFalse(body.contains(name), file + " still references " + name + " inside neighborChanged");
		}
	}

	@Test
	void noMigratedBodyReadsAPositionParameterName() {
		for (String file : MIGRATED) {
			String body = bodyOf(SOURCE_ROOT.resolve(file));
			for (String name : List.of("fromPos", "neighborPos", "neighbourPos", "updatePos")) {
				assertFalse(body.contains(name),
					file + " still references " + name + " inside neighborChanged");
			}
		}
	}

	private static java.util.Map<String, String> overrides() {
		java.util.Map<String, String> result = new java.util.TreeMap<>();
		try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
			for (Path path : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				String source = Files.readString(path);
				int index = source.indexOf("public void neighborChanged(");
				if (index < 0) {
					continue;
				}
				String params = parameterList(source, index + "public void neighborChanged".length());
				List<String> split = splitTopLevel(params);
				result.put(SOURCE_ROOT.relativize(path).toString().replace('\\', '/'), split.get(4));
			}
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
		return result;
	}

	private static String bodyOf(Path path) {
		try {
			String source = Files.readString(path);
			int index = source.indexOf("public void neighborChanged(");
			int open = source.indexOf('{', index);
			int depth = 1;
			int cursor = open + 1;
			while (depth > 0) {
				char c = source.charAt(cursor++);
				if (c == '{') depth++;
				else if (c == '}') depth--;
			}
			return source.substring(open + 1, cursor - 1);
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	private static String parameterList(String source, int afterName) {
		int open = source.indexOf('(', afterName);
		int depth = 1;
		int cursor = open + 1;
		while (depth > 0) {
			char c = source.charAt(cursor++);
			if (c == '(') depth++;
			else if (c == ')') depth--;
		}
		return source.substring(open + 1, cursor - 1);
	}

	private static List<String> splitTopLevel(String params) {
		List<String> out = new ArrayList<>();
		int depth = 0;
		StringBuilder current = new StringBuilder();
		for (char c : params.toCharArray()) {
			if (c == '<') depth++;
			else if (c == '>') depth--;
			if (c == ',' && depth == 0) {
				out.add(current.toString().trim());
				current.setLength(0);
			} else {
				current.append(c);
			}
		}
		out.add(current.toString().trim());
		return out;
	}
}
