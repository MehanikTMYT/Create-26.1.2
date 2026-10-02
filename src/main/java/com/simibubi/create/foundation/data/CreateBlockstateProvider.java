package com.simibubi.create.foundation.data;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

import com.tterrag.registrate.AbstractRegistrate;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.BlockModelBuilder;
import com.tterrag.registrate.providers.generators.BlockModelProvider;
import com.tterrag.registrate.providers.generators.ConfiguredModel;
import com.tterrag.registrate.providers.generators.ModelFile;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import com.tterrag.registrate.util.nullness.NonNullSupplier;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * Create's blockstate provider for Registrate 26.1.
 *
 * <p>PORT(26.1): Registrate replaced {@code RegistrateBlockstateProvider} (NeoForge's variant/multipart builders
 * and model-file handles) with {@link RegistrateBlockModelGenerator}, a vanilla {@code BlockModelGenerators}, and
 * {@code blockstate(...)} now takes a supplier of the generator callback. Create has ~170 blockstate callbacks,
 * almost all written in the old provider vocabulary. This class is that vocabulary's <em>Create subset</em>,
 * re-expressed in the 26.1 model API, so the callbacks migrate by wrapping rather than by being rewritten one by
 * one:
 *
 * <pre>{@code .blockstate(CreateBlockstateProvider.of((c, p) -> p.horizontalBlock(c.get(), model)))}</pre>
 *
 * <p>It <em>is</em> a {@link RegistrateBlockModelGenerator}, so generators already migrated to the 26.1 API
 * ({@link SpecialBlockStateGen} and friends) accept it unchanged, and it forwards every blockstate and model to the
 * generator Registrate handed in. Model handles are the {@link ModelFile}/{@link ConfiguredModel} shims shipped in
 * the vendored Registrate build; rotations go through {@link CreateBlockStateModels}.
 *
 * <p>Semantics follow the old NeoForge provider: the {@code horizontal*}/{@code directional*} helpers keep their
 * default 180 degree angle offset, variant builders must cover every state, and builders filled incrementally
 * (multipart, partial states) are emitted when the callback returns.
 */
public class CreateBlockstateProvider extends RegistrateBlockModelGenerator {

	private static final int DEFAULT_ANGLE_OFFSET = 180;

	private final String modid;
	private final Models models;
	private final List<Runnable> pending = new ArrayList<>();

	protected CreateBlockstateProvider(AbstractRegistrate<?> registrate, RegistrateBlockModelGenerator generator) {
		super(registrate, generator.blockStateOutput, generator.itemModelOutput, generator.modelOutput);
		this.modid = registrate.getModid();
		this.models = new Models(modid, generator.modelOutput);
	}

	/** Adapts a callback written against this provider to {@code BlockBuilder#blockstate}. */
	public static <T extends Block> NonNullSupplier<NonNullBiConsumer<DataGenContext<Block, T>, RegistrateBlockModelGenerator>> of(
		NonNullBiConsumer<DataGenContext<Block, T>, ? super CreateBlockstateProvider> callback) {
		return () -> (ctx, generator) -> {
			CreateBlockstateProvider provider = wrap(generator);
			callback.accept(ctx, provider);
			provider.flush();
		};
	}

	/**
	 * The provider for {@code generator}. One instance per generator: the old provider de-duplicated model builders
	 * by name, and the 26.1 model collector rejects a model id written twice, so every callback of a datagen run
	 * must share the same {@link #models()}.
	 */
	public static synchronized CreateBlockstateProvider wrap(RegistrateBlockModelGenerator generator) {
		if (generator instanceof CreateBlockstateProvider provider)
			return provider;
		return PROVIDERS.computeIfAbsent(generator, g -> {
			AbstractRegistrate<?> registrate =
				ObfuscationReflectionHelper.getPrivateValue(RegistrateBlockModelGenerator.class, g, "parent");
			return new CreateBlockstateProvider(registrate, g);
		});
	}

	private static final Map<RegistrateBlockModelGenerator, CreateBlockstateProvider> PROVIDERS = new WeakHashMap<>();

	/** Emits builders that were filled incrementally. Called by {@link #of} once the callback has returned. */
	public void flush() {
		List<Runnable> toRun = new ArrayList<>(pending);
		pending.clear();
		toRun.forEach(Runnable::run);
	}

	// ---- models ---------------------------------------------------------------------------------------------

	public Models models() {
		return models;
	}

	public String modid() {
		return modid;
	}

	public Identifier blockTextureLocation(Block block) {
		Identifier name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
		return Identifier.fromNamespaceAndPath(name.getNamespace(), "block/" + name.getPath());
	}

	public static MultiVariant toMultiVariant(ConfiguredModel... models) {
		return combine(Arrays.stream(models)
			.map(ConfiguredModel::toMultiVariant)
			.toList());
	}

	/** Several models as one random-choice variant list, as the old {@code ConfiguredModel[]} meant. */
	public static MultiVariant combine(List<MultiVariant> models) {
		if (models.size() == 1)
			return models.get(0);
		List<Weighted<Variant>> variants = new ArrayList<>();
		for (MultiVariant model : models)
			variants.addAll(model.variants()
				.unwrap());
		return new MultiVariant(WeightedList.of(variants));
	}

	public static MultiVariant toMultiVariant(ModelFile model) {
		return CreateBlockStateModels.model(model.getLocation());
	}

	/**
	 * The model file behind a plain, single-model {@link MultiVariant} (what {@code AssetLookup} returns), for old
	 * code that feeds it to {@link ConfiguredModel} or a multipart part.
	 */
	public static ModelFile file(MultiVariant model) {
		List<Weighted<Variant>> variants = model.variants()
			.unwrap();
		if (variants.size() != 1)
			throw new IllegalArgumentException("Expected a single model, got " + variants.size());
		return new ModelFile(variants.get(0)
			.value()
			.modelLocation());
	}

	/** Identity, so generators mixing old handles and {@code AssetLookup} results can wrap every return. */
	public static MultiVariant toMultiVariant(MultiVariant model) {
		return model;
	}

	/**
	 * The shim provider, with the old provider's rule that a model name maps to one builder, plus the vanilla-parent
	 * shapes of NeoForge's old {@code BlockModelProvider} that Create's generators still call (same parents, texture
	 * keys and names, so generated assets keep their paths).
	 */
	public static class Models extends BlockModelProvider {
		private final Map<Identifier, BlockModelBuilder> builders = new HashMap<>();
		private final String modid;
		private final java.util.function.BiConsumer<Identifier, ModelInstance> output;

		Models(String modid, java.util.function.BiConsumer<Identifier, ModelInstance> output) {
			super(modid, output);
			this.modid = modid;
			this.output = output;
		}

		/**
		 * Writes a block model given as finished JSON. PORT(26.1): the vendored Registrate's ModelBuilder element
		 * builder records nothing (from/to/face are no-ops, its toJson writes only parent and textures), so models
		 * with custom elements are assembled by the caller and written here.
		 */
		public ModelFile.ExistingModelFile rawModel(String name, JsonObject json) {
			Identifier location = Identifier.fromNamespaceAndPath(modid, name.startsWith("block/") ? name : "block/" + name);
			output.accept(location, () -> json);
			return new ModelFile.ExistingModelFile(location);
		}

		private BlockModelBuilder sideBottomTop(String name, String parent, Identifier side, Identifier bottom,
			Identifier top) {
			return withExistingParent(name, mcLoc(parent)).texture("side", side)
				.texture("bottom", bottom)
				.texture("top", top);
		}

		public BlockModelBuilder cubeBottomTop(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/cube_bottom_top", side, bottom, top);
		}

		public BlockModelBuilder cubeColumnHorizontal(String name, Identifier side, Identifier end) {
			return withExistingParent(name, mcLoc("block/cube_column_horizontal")).texture("side", side)
				.texture("end", end);
		}

		public BlockModelBuilder slab(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/slab", side, bottom, top);
		}

		public BlockModelBuilder slabTop(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/slab_top", side, bottom, top);
		}

		public BlockModelBuilder stairs(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/stairs", side, bottom, top);
		}

		public BlockModelBuilder stairsInner(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/inner_stairs", side, bottom, top);
		}

		public BlockModelBuilder stairsOuter(String name, Identifier side, Identifier bottom, Identifier top) {
			return sideBottomTop(name, "block/outer_stairs", side, bottom, top);
		}

		public BlockModelBuilder wallPost(String name, Identifier wall) {
			return withExistingParent(name, mcLoc("block/template_wall_post")).texture("wall", wall);
		}

		public BlockModelBuilder wallSide(String name, Identifier wall) {
			return withExistingParent(name, mcLoc("block/template_wall_side")).texture("wall", wall);
		}

		public BlockModelBuilder wallSideTall(String name, Identifier wall) {
			return withExistingParent(name, mcLoc("block/template_wall_side_tall")).texture("wall", wall);
		}

		private BlockModelBuilder pane(String name, String parent, Identifier pane, Identifier edge) {
			BlockModelBuilder builder = withExistingParent(name, mcLoc(parent)).texture("pane", pane);
			return edge == null ? builder : builder.texture("edge", edge);
		}

		public BlockModelBuilder panePost(String name, Identifier pane, Identifier edge) {
			return pane(name, "block/template_glass_pane_post", pane, edge);
		}

		public BlockModelBuilder paneSide(String name, Identifier pane, Identifier edge) {
			return pane(name, "block/template_glass_pane_side", pane, edge);
		}

		public BlockModelBuilder paneSideAlt(String name, Identifier pane, Identifier edge) {
			return pane(name, "block/template_glass_pane_side_alt", pane, edge);
		}

		public BlockModelBuilder paneNoSide(String name, Identifier pane) {
			return pane(name, "block/template_glass_pane_noside", pane, null);
		}

		public BlockModelBuilder paneNoSideAlt(String name, Identifier pane) {
			return pane(name, "block/template_glass_pane_noside_alt", pane, null);
		}

		@Override
		public BlockModelBuilder getBuilder(String name) {
			Identifier location = name.contains(":") ? Identifier.parse(name)
				: Identifier.fromNamespaceAndPath(modid,
					name.startsWith("block/") || name.startsWith("item/") ? name : "block/" + name);
			return builders.computeIfAbsent(location, $ -> super.getBuilder(name));
		}

		/**
		 * NeoForge 1.21's model provider put a bare model id (no folder, e.g. {@code mcLoc("air")},
		 * {@code modLoc("cut_andesite")}) under {@code block/} - "extendWithFolder". Create's generators rely on that;
		 * Registrate 26.1 takes the id as is, which wrote model refs like {@code minecraft:air}.
		 */
		@Override
		public ModelFile.ExistingModelFile getExistingFile(Identifier location) {
			return super.getExistingFile(extendWithFolder(location));
		}

		@Override
		public BlockModelBuilder withExistingParent(String name, Identifier parent) {
			return super.withExistingParent(name, extendWithFolder(parent));
		}

		private static Identifier extendWithFolder(Identifier location) {
			return location.getPath()
				.contains("/") ? location : location.withPrefix("block/");
		}
	}

	// ---- vanilla shape families -----------------------------------------------------------------------
	//
	// NeoForge's old stairs/slab/wall/door/trapdoor/pane helpers. Models come from Models above; the blockstates
	// use vanilla's own BlockModelGenerators dispatches, which are what those helpers encoded by hand.

	public void stairsBlock(StairBlock block, Identifier texture) {
		stairsBlock(block, texture, texture, texture);
	}

	public void stairsBlock(StairBlock block, Identifier side, Identifier bottom, Identifier top) {
		String name = nameOf(block);
		stairsBlock(block, models.stairs(name, side, bottom, top), models.stairsInner(name + "_inner", side, bottom, top),
			models.stairsOuter(name + "_outer", side, bottom, top));
	}

	public void stairsBlock(StairBlock block, ModelFile stairs, ModelFile inner, ModelFile outer) {
		blockStateOutput.accept(BlockModelGenerators.createStairs(block, toMultiVariant(inner), toMultiVariant(stairs),
			toMultiVariant(outer)));
	}

	public void slabBlock(SlabBlock block, Identifier doubleSlab, Identifier texture) {
		slabBlock(block, doubleSlab, texture, texture, texture);
	}

	public void slabBlock(SlabBlock block, Identifier doubleSlab, Identifier side, Identifier bottom, Identifier top) {
		String name = nameOf(block);
		slabBlock(block, models.slab(name, side, bottom, top), models.slabTop(name + "_top", side, bottom, top),
			models.getExistingFile(doubleSlab));
	}

	public void slabBlock(SlabBlock block, ModelFile bottom, ModelFile top, ModelFile doubleSlab) {
		blockStateOutput.accept(BlockModelGenerators.createSlab(block, toMultiVariant(bottom), toMultiVariant(top),
			toMultiVariant(doubleSlab)));
	}

	/** Models are named {@code <name>_wall_post/_side/_side_tall}, as NeoForge's helper named them. */
	public void wallBlock(WallBlock block, String name, Identifier texture) {
		String baseName = name + "_wall";
		blockStateOutput.accept(BlockModelGenerators.createWall(block,
			toMultiVariant(models.wallPost(baseName + "_post", texture)),
			toMultiVariant(models.wallSide(baseName + "_side", texture)),
			toMultiVariant(models.wallSideTall(baseName + "_side_tall", texture))));
	}

	public void doorBlock(DoorBlock block, ModelFile bottomLeft, ModelFile bottomLeftOpen, ModelFile bottomRight,
		ModelFile bottomRightOpen, ModelFile topLeft, ModelFile topLeftOpen, ModelFile topRight, ModelFile topRightOpen) {
		blockStateOutput.accept(BlockModelGenerators.createDoor(block, toMultiVariant(bottomLeft),
			toMultiVariant(bottomLeftOpen), toMultiVariant(bottomRight), toMultiVariant(bottomRightOpen),
			toMultiVariant(topLeft), toMultiVariant(topLeftOpen), toMultiVariant(topRight), toMultiVariant(topRightOpen)));
	}

	public void trapdoorBlock(TrapDoorBlock block, ModelFile bottom, ModelFile top, ModelFile open, boolean orientable) {
		MultiVariant topModel = toMultiVariant(top);
		MultiVariant bottomModel = toMultiVariant(bottom);
		MultiVariant openModel = toMultiVariant(open);
		blockStateOutput.accept(orientable ? BlockModelGenerators.createOrientableTrapdoor(block, topModel, bottomModel, openModel)
			: BlockModelGenerators.createTrapdoor(block, topModel, bottomModel, openModel));
	}

	public void paneBlock(IronBarsBlock block, Identifier pane, Identifier edge) {
		String name = nameOf(block);
		paneBlock(block, models.panePost(name + "_post", pane, edge), models.paneSide(name + "_side", pane, edge),
			models.paneSideAlt(name + "_side_alt", pane, edge), models.paneNoSide(name + "_noside", pane),
			models.paneNoSideAlt(name + "_noside_alt", pane));
	}

	/** NeoForge's pane multipart: a post, and per horizontal side a connected or unconnected part. */
	public void paneBlock(IronBarsBlock block, ModelFile post, ModelFile side, ModelFile sideAlt, ModelFile noSide,
		ModelFile noSideAlt) {
		MultipartBuilder builder = getMultipartBuilder(block).part()
			.modelFile(post)
			.addModel()
			.end();
		CrossCollisionBlock.PROPERTY_BY_DIRECTION.forEach((dir, property) -> {
			if (!dir.getAxis()
				.isHorizontal())
				return;
			boolean alt = dir == Direction.SOUTH;
			builder.part()
				.modelFile(alt || dir == Direction.WEST ? sideAlt : side)
				.rotationY(dir.getAxis() == Axis.X ? 90 : 0)
				.addModel()
				.condition(property, true)
				.end()
				.part()
				.modelFile(alt || dir == Direction.EAST ? noSideAlt : noSide)
				.rotationY(dir == Direction.WEST ? 270 : dir == Direction.SOUTH ? 90 : 0)
				.addModel()
				.condition(property, false)
				.end();
		});
	}

	// ---- simple shapes ----------------------------------------------------------------------------------
	//
	// Model arguments come as either a ModelFile (old handle, e.g. models().getExistingFile) or a MultiVariant
	// (26.1 handle, e.g. AssetLookup). Per-state functions take MultiVariant only: overloading on two lambda return
	// types would make every implicitly typed callback ambiguous.

	public void simpleBlock(Block block) {
		simpleBlock(block, models.cubeAll(nameOf(block), blockTextureLocation(block)));
	}

	public void simpleBlock(Block block, ModelFile model) {
		simpleBlock(block, toMultiVariant(model));
	}

	public void simpleBlock(Block block, MultiVariant model) {
		blockStateOutput.accept(CreateBlockStateModels.simple(block, model));
	}

	public void simpleBlock(Block block, ConfiguredModel... models) {
		simpleBlock(block, toMultiVariant(models));
	}

	/** NeoForge's {@code axisBlock(block, side, end)}: a column model and its horizontal variant. */
	public void axisBlock(RotatedPillarBlock block, Identifier side, Identifier end) {
		String name = nameOf(block);
		axisBlock(block, models.cubeColumn(name, side, end), models.cubeColumnHorizontal(name + "_horizontal", side, end));
	}

	public void axisBlock(RotatedPillarBlock block, ModelFile vertical, ModelFile horizontal) {
		axisBlock(block, toMultiVariant(vertical), toMultiVariant(horizontal));
	}

	public void axisBlock(RotatedPillarBlock block, MultiVariant vertical, MultiVariant horizontal) {
		perState(block, state -> {
			Axis axis = state.getValue(BlockStateProperties.AXIS);
			return rotated(axis == Axis.Y ? vertical : horizontal, axis == Axis.Y ? 0 : 90, axis == Axis.X ? 90 : 0);
		}, BlockStateProperties.WATERLOGGED);
	}

	public void horizontalBlock(Block block, ModelFile model) {
		horizontalBlock(block, toMultiVariant(model));
	}

	public void horizontalBlock(Block block, ModelFile model, int angleOffset) {
		horizontalBlock(block, toMultiVariant(model), angleOffset);
	}

	public void horizontalBlock(Block block, MultiVariant model) {
		horizontalBlock(block, model, DEFAULT_ANGLE_OFFSET);
	}

	public void horizontalBlock(Block block, MultiVariant model, int angleOffset) {
		horizontalBlock(block, $ -> model, angleOffset);
	}

	public void horizontalBlock(Block block, Function<BlockState, MultiVariant> modelFunc) {
		horizontalBlock(block, modelFunc, DEFAULT_ANGLE_OFFSET);
	}

	public void horizontalBlock(Block block, Function<BlockState, MultiVariant> modelFunc, int angleOffset) {
		perState(block, state -> rotated(modelFunc.apply(state), 0,
			(int) state.getValue(BlockStateProperties.HORIZONTAL_FACING)
				.toYRot() + angleOffset));
	}

	public void horizontalFaceBlock(Block block, ModelFile model) {
		horizontalFaceBlock(block, toMultiVariant(model));
	}

	public void horizontalFaceBlock(Block block, ModelFile model, int angleOffset) {
		horizontalFaceBlock(block, toMultiVariant(model), angleOffset);
	}

	public void horizontalFaceBlock(Block block, MultiVariant model) {
		horizontalFaceBlock(block, model, DEFAULT_ANGLE_OFFSET);
	}

	public void horizontalFaceBlock(Block block, MultiVariant model, int angleOffset) {
		horizontalFaceBlock(block, $ -> model, angleOffset);
	}

	public void horizontalFaceBlock(Block block, Function<BlockState, MultiVariant> modelFunc) {
		horizontalFaceBlock(block, modelFunc, DEFAULT_ANGLE_OFFSET);
	}

	public void horizontalFaceBlock(Block block, Function<BlockState, MultiVariant> modelFunc, int angleOffset) {
		perState(block, state -> {
			AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
			return rotated(modelFunc.apply(state), face == AttachFace.CEILING ? 180 : face == AttachFace.WALL ? 90 : 0,
				(int) state.getValue(BlockStateProperties.HORIZONTAL_FACING)
					.toYRot() + angleOffset + (face == AttachFace.CEILING ? 180 : 0));
		});
	}

	public void directionalBlock(Block block, ModelFile model) {
		directionalBlock(block, toMultiVariant(model));
	}

	public void directionalBlock(Block block, ModelFile model, int angleOffset) {
		directionalBlock(block, toMultiVariant(model), angleOffset);
	}

	public void directionalBlock(Block block, MultiVariant model) {
		directionalBlock(block, model, DEFAULT_ANGLE_OFFSET);
	}

	public void directionalBlock(Block block, MultiVariant model, int angleOffset) {
		directionalBlock(block, $ -> model, angleOffset);
	}

	public void directionalBlock(Block block, Function<BlockState, MultiVariant> modelFunc) {
		directionalBlock(block, modelFunc, DEFAULT_ANGLE_OFFSET);
	}

	public void directionalBlock(Block block, Function<BlockState, MultiVariant> modelFunc, int angleOffset) {
		perState(block, state -> {
			Direction dir = state.getValue(BlockStateProperties.FACING);
			return rotated(modelFunc.apply(state), dir == Direction.DOWN ? 180 : dir.getAxis()
				.isHorizontal() ? 90 : 0, dir.getAxis()
				.isVertical() ? 0 : (int) dir.toYRot() + angleOffset);
		});
	}

	/** A model per state, rotations already applied; {@code ignored} properties must not affect the model. */
	public void perState(Block block, Function<BlockState, MultiVariant> modelForState, Property<?>... ignored) {
		blockStateOutput.accept(CreateBlockStateModels.forEachState(block, modelForState, ignored));
	}

	/** {@code model} turned by whole degrees, normalised the way the old provider accepted them. */
	public static MultiVariant rotated(MultiVariant model, int x, int y) {
		return model.with(CreateBlockStateModels.rotate(
			new CreateOrientation.Rotation(Math.floorMod(x, 360), Math.floorMod(y, 360))));
	}

	public static MultiVariant rotated(MultiVariant model, int x, int y, boolean uvLock) {
		MultiVariant result = rotated(model, x, y);
		return uvLock ? result.with(VariantMutator.UV_LOCK.withValue(true)) : result;
	}

	// ---- builders -----------------------------------------------------------------------------------------

	public VariantBuilder getVariantBuilder(Block block) {
		return new VariantBuilder(block);
	}

	public MultipartBuilder getMultipartBuilder(Block block) {
		return new MultipartBuilder(block);
	}

	/** Old {@code VariantBlockStateBuilder}: a model per state, set for all states or per partial state. */
	public class VariantBuilder {
		private final Block block;
		private final Map<BlockState, ConfiguredModel[]> models = new HashMap<>();
		private Property<?>[] ignored = new Property<?>[0];
		private boolean scheduled;

		VariantBuilder(Block block) {
			this.block = block;
		}

		public VariantBuilder forAllStates(Function<BlockState, ConfiguredModel[]> mapper) {
			return forAllStatesExcept(mapper);
		}

		public VariantBuilder forAllStatesExcept(Function<BlockState, ConfiguredModel[]> mapper,
			Property<?>... ignoredProperties) {
			this.ignored = ignoredProperties;
			for (BlockState state : block.getStateDefinition()
				.getPossibleStates())
				models.putIfAbsent(state, mapper.apply(state));
			schedule();
			return this;
		}

		public PartialState partialState() {
			return new PartialState(this);
		}

		void set(Map<Property<?>, Comparable<?>> partial, ConfiguredModel[] configured) {
			for (BlockState state : block.getStateDefinition()
				.getPossibleStates()) {
				boolean matches = partial.entrySet()
					.stream()
					.allMatch(e -> state.getValue(e.getKey())
						.equals(e.getValue()));
				if (matches)
					models.put(state, configured);
			}
			schedule();
		}

		private void schedule() {
			if (scheduled)
				return;
			scheduled = true;
			pending.add(this::emit);
		}

		private void emit() {
			blockStateOutput.accept(CreateBlockStateModels.forEachState(block, state -> {
				ConfiguredModel[] configured = models.get(state);
				if (configured == null)
					throw new IllegalStateException("Blockstate for " + block + " has no model for " + state);
				return toMultiVariant(configured);
			}, ignored));
		}
	}

	public class PartialState {
		private final VariantBuilder owner;
		private final Map<Property<?>, Comparable<?>> values = new HashMap<>();

		PartialState(VariantBuilder owner) {
			this.owner = owner;
		}

		public <T extends Comparable<T>> PartialState with(Property<T> property, T value) {
			values.put(property, value);
			return this;
		}

		public VariantBuilder setModels(ConfiguredModel... models) {
			owner.set(values, models);
			return owner;
		}

		public VariantBuilder addModels(ConfiguredModel... models) {
			return setModels(models);
		}

		public ConfiguredModelBuilder modelForState() {
			return new ConfiguredModelBuilder(this);
		}
	}

	/** Old {@code ConfiguredModel.builder()} bound to a partial state ({@code modelForState()...addModel()}). */
	public class ConfiguredModelBuilder {
		private final PartialState state;
		private final ConfiguredModel.Builder builder = ConfiguredModel.builder();

		ConfiguredModelBuilder(PartialState state) {
			this.state = state;
		}

		public ConfiguredModelBuilder modelFile(ModelFile model) {
			builder.modelFile(model);
			return this;
		}

		public ConfiguredModelBuilder rotationX(int rotation) {
			builder.rotationX(rotation);
			return this;
		}

		public ConfiguredModelBuilder rotationY(int rotation) {
			builder.rotationY(rotation);
			return this;
		}

		public ConfiguredModelBuilder uvLock(boolean uvLock) {
			builder.uvLock(uvLock);
			return this;
		}

		public VariantBuilder addModel() {
			return state.setModels(builder.build());
		}
	}

	/** Old {@code MultiPartBlockStateBuilder}: parts guarded by AND-ed property conditions. */
	public class MultipartBuilder {
		private final Block block;
		private final MultiPartGenerator generator;

		MultipartBuilder(Block block) {
			this.block = block;
			this.generator = MultiPartGenerator.multiPart(block);
			pending.add(() -> blockStateOutput.accept(generator));
		}

		public PartModelBuilder part() {
			return new PartModelBuilder(this);
		}

		void add(MultiVariant variant, List<ConditionTerm<?>> conditions) {
			if (conditions.isEmpty()) {
				generator.with(variant);
				return;
			}
			ConditionBuilder condition = new ConditionBuilder();
			for (ConditionTerm<?> term : conditions)
				term.addTo(condition);
			generator.with(condition, variant);
		}

		public Block block() {
			return block;
		}
	}

	public class PartModelBuilder {
		private final MultipartBuilder owner;
		private final List<MultiVariant> done = new ArrayList<>();
		private MultiVariant model;
		private int x, y;
		private boolean uvLock;

		PartModelBuilder(MultipartBuilder owner) {
			this.owner = owner;
		}

		public PartModelBuilder modelFile(ModelFile model) {
			return modelFile(toMultiVariant(model));
		}

		public PartModelBuilder modelFile(MultiVariant model) {
			this.model = model;
			return this;
		}

		public PartModelBuilder rotationX(int rotation) {
			x = rotation;
			return this;
		}

		public PartModelBuilder rotationY(int rotation) {
			y = rotation;
			return this;
		}

		public PartModelBuilder uvLock(boolean uvLock) {
			this.uvLock = uvLock;
			return this;
		}

		public PartModelBuilder nextModel() {
			done.add(current());
			model = null;
			x = y = 0;
			uvLock = false;
			return this;
		}

		private MultiVariant current() {
			if (model == null)
				throw new IllegalStateException("Multipart model for " + owner.block() + " has no model file");
			return rotated(model, x, y, uvLock);
		}

		public PartBuilder addModel() {
			done.add(current());
			return new PartBuilder(owner, combine(done));
		}
	}

	public class PartBuilder {
		private final MultipartBuilder owner;
		private final MultiVariant models;
		private final List<ConditionTerm<?>> conditions = new ArrayList<>();

		PartBuilder(MultipartBuilder owner, MultiVariant models) {
			this.owner = owner;
			this.models = models;
		}

		@SafeVarargs
		public final <T extends Comparable<T>> PartBuilder condition(Property<T> property, T... values) {
			conditions.add(new ConditionTerm<>(property, Arrays.asList(values)));
			return this;
		}

		public MultipartBuilder end() {
			owner.add(models, conditions);
			return owner;
		}
	}

	private record ConditionTerm<T extends Comparable<T>>(Property<T> property, List<T> values) {
		@SuppressWarnings("unchecked")
		void addTo(ConditionBuilder condition) {
			T first = values.get(0);
			T[] rest = values.subList(1, values.size())
				.toArray(size -> (T[]) java.lang.reflect.Array.newInstance(property.getValueClass(), size));
			condition.term(property, first, rest);
		}
	}

	// ---- helpers ------------------------------------------------------------------------------------------

	private static String nameOf(Block block) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block)
			.getPath();
	}
}
