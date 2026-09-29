package com.simibubi.create.foundation.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.simibubi.create.foundation.data.CreateOrientation.Rotation;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.blockstates.BlockModelDefinitionGenerator;
import net.minecraft.client.data.models.blockstates.PropertyValueList;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The operations Create's blockstate generation actually performs, expressed in the 26.1.2 model API.
 *
 * <p>Create's old generators repeated a handful of shapes: one model for every state, a model turned by an axis,
 * a model turned by a facing, a wheel lying flat, a model chosen by a facing/axis pair. Each was written as a
 * {@code ConfiguredModel.builder()} chain, and the whole vocabulary those chains were built from - the model file
 * handle, the integer rotations, the variant builder - was removed from the platform.
 *
 * <p>This class is not that vocabulary rebuilt. It is the list of things Create does, and nothing else: there is
 * no general "configured model", no rotation setter, no way to express a shape Create does not use. Anything the
 * mod needs that is not here has to be added here, deliberately, which is the point - a faithful reimplementation
 * of the old builder would let the next migration be as invisible as this one nearly was.
 *
 * <p>The rotations come from {@link CreateOrientation} and are tested against the resources Create's own
 * generators produced before the move.
 */
public final class CreateBlockStateModels {

    private CreateBlockStateModels() {
    }

    // ---- models ------------------------------------------------------------------------------------------

    /** A reference to an existing, hand-authored model. Create authors most of its blocks this way. */
    public static MultiVariant model(Identifier model) {
        return new MultiVariant(WeightedList.of(new Variant(model)));
    }

    /** The model at {@code block/<name>}, which is where Create keeps a block's standard model. */
    public static MultiVariant standardModel(String modId, String name) {
        return model(Identifier.fromNamespaceAndPath(modId, "block/" + name));
    }

    /**
     * One of a block's partial models, at {@code block/<name>/<part>}.
     * <p>
     * The old helper spelled these with an underscore-joined suffix list; the caller now passes the finished
     * path segment, because building it from varargs hid which files a block actually expected to exist.
     */
    public static MultiVariant partialModel(String modId, String name, String part) {
        return model(Identifier.fromNamespaceAndPath(modId, "block/" + name + "/" + part));
    }

    // ---- rotation as a state-driven mutation --------------------------------------------------------------

    /** Applies a rotation to a variant, omitting the parts that are already the default. */
    public static VariantMutator rotate(Rotation rotation) {
        VariantMutator mutator = variant -> variant;
        if (rotation.x() != 0) {
            mutator = mutator.then(VariantMutator.X_ROT.withValue(rotation.xQuadrant()));
        }
        if (rotation.y() != 0) {
            mutator = mutator.then(VariantMutator.Y_ROT.withValue(rotation.yQuadrant()));
        }
        return mutator;
    }

    // The property is a parameter rather than a constant so that a block using its own facing property - Create
    // has several - goes through exactly this code instead of a copy of it.

    /** The same model everywhere, turned by the block's axis. */
    public static PropertyDispatch<VariantMutator> byAxis(EnumProperty<Axis> axisProperty) {
        return PropertyDispatch.modify(axisProperty).generate(axis -> rotate(CreateOrientation.forAxis(axis)));
    }

    public static PropertyDispatch<VariantMutator> byAxis() {
        return byAxis(BlockStateProperties.AXIS);
    }

    /** The same model everywhere, turned by a horizontal axis. */
    public static PropertyDispatch<VariantMutator> byHorizontalAxis(EnumProperty<Axis> axisProperty) {
        return PropertyDispatch.modify(axisProperty)
                .generate(axis -> rotate(CreateOrientation.forHorizontalAxis(axis)));
    }

    public static PropertyDispatch<VariantMutator> byHorizontalAxis() {
        return byHorizontalAxis(BlockStateProperties.HORIZONTAL_AXIS);
    }

    /** The same model everywhere, turned to a full facing. */
    public static PropertyDispatch<VariantMutator> byFacing(EnumProperty<Direction> facingProperty) {
        return PropertyDispatch.modify(facingProperty)
                .generate(facing -> rotate(CreateOrientation.forFacing(facing)));
    }

    public static PropertyDispatch<VariantMutator> byFacing() {
        return byFacing(BlockStateProperties.FACING);
    }

    /** The same model everywhere, turned to a horizontal facing. */
    public static PropertyDispatch<VariantMutator> byHorizontalFacing(EnumProperty<Direction> facingProperty) {
        return PropertyDispatch.modify(facingProperty)
                .generate(facing -> rotate(CreateOrientation.forHorizontalFacing(facing)));
    }

    public static PropertyDispatch<VariantMutator> byHorizontalFacing() {
        return byHorizontalFacing(BlockStateProperties.HORIZONTAL_FACING);
    }

    /** A wheel lying flat, turned to a horizontal facing. */
    public static PropertyDispatch<VariantMutator> byHorizontalWheel(EnumProperty<Direction> facingProperty) {
        return PropertyDispatch.modify(facingProperty)
                .generate(facing -> rotate(CreateOrientation.forHorizontalWheel(facing)));
    }

    public static PropertyDispatch<VariantMutator> byHorizontalWheel() {
        return byHorizontalWheel(BlockStateProperties.HORIZONTAL_FACING);
    }

    /**
     * A facing/axis pair that chooses <em>both</em> the model and the rotation.
     * <p>
     * This one cannot be a mutator: the model itself differs between states, so the dispatch has to produce whole
     * variants rather than modifications of one.
     *
     * @param modelForOrientation given "does this state use the vertical model", the model to use
     */
    public static PropertyDispatch<MultiVariant> byDirectionalAxis(EnumProperty<Direction> facingProperty,
            net.minecraft.world.level.block.state.properties.BooleanProperty axisAlongFirstProperty,
            Function<Boolean, MultiVariant> modelForOrientation) {
        return PropertyDispatch.initial(facingProperty, axisAlongFirstProperty)
                .generate((facing, alongFirst) -> modelForOrientation
                        .apply(CreateOrientation.directionalAxisUsesVerticalModel(facing, alongFirst))
                        .with(rotate(CreateOrientation.forDirectionalAxis(facing, alongFirst))));
    }


    // ---- a model per state, ignoring properties that do not change it -------------------------------------

    /**
     * Create's own dispatch shape: one model for every state, with named properties left out of the decision.
     *
     * <p>The old generators wrote this as {@code forAllStatesExcept(fn, WATERLOGGED)}, and it is the single most
     * common thing Create's datagen does. 26.1.2 has no equivalent: {@link PropertyDispatch} is typed by arity,
     * so it can dispatch on one to five <em>named</em> properties and cannot express "every property this block
     * happens to have, except these". Expressing it needs the state list, which is why this exists.
     *
     * <p>It is stricter than what it replaces. Two states that differ only in an ignored property must produce
     * the same model, and if they do not, that is a generator bug rather than a last-writer-wins race - so it
     * throws instead of silently keeping one of them.
     */
    public static BlockModelDefinitionGenerator forEachState(Block block,
            Function<BlockState, MultiVariant> modelForState, Property<?>... ignoredProperties) {
        Set<Property<?>> ignored = Set.of(ignoredProperties);
        Map<String, MultiVariant> variants = new LinkedHashMap<>();
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            // getValues() already yields property/value pairs; nothing needs to be looked up again.
            String key = variantKey(state.getValues().toList(), ignored);
            MultiVariant variant = modelForState.apply(state);
            MultiVariant previous = variants.putIfAbsent(key, variant);
            if (previous != null && !previous.equals(variant)) {
                throw new IllegalStateException("Block " + block + " maps state key '" + key
                        + "' to two different models; an ignored property is affecting the model");
            }
        }
        return new StateVariants(block, Map.copyOf(variants));
    }

    /**
     * The variant key for a set of property values, with the ignored ones dropped.
     * <p>
     * Kept separate and free of block state so the rule can be tested: which properties reach the key is the
     * whole decision, and getting it wrong either collapses distinct states or emits states the block cannot be in.
     */
    public static String variantKey(List<Property.Value<?>> values, Set<Property<?>> ignored) {
        List<Property.Value<?>> kept = new ArrayList<>();
        for (Property.Value<?> value : values) {
            if (!ignored.contains(value.property())) {
                kept.add(value);
            }
        }
        return PropertyValueList.of(kept.toArray(Property.Value<?>[]::new)).getKey();
    }

    /**
     * A finished per-state dispatch, in the form the model provider consumes.
     * <p>
     * {@link BlockModelDefinitionGenerator} is the platform's own extension point, and building the dispatcher
     * here is the same construction {@code MultiVariantGenerator.create()} performs - the difference is only
     * which properties decided the keys.
     */
    private record StateVariants(Block block, Map<String, MultiVariant> variants)
            implements BlockModelDefinitionGenerator {
        @Override
        public BlockStateModelDispatcher create() {
            Map<String, BlockStateModel.Unbaked> unbaked = new LinkedHashMap<>();
            variants.forEach((key, variant) -> unbaked.put(key, variant.toUnbaked()));
            return new BlockStateModelDispatcher(
                    Optional.of(new BlockStateModelDispatcher.SimpleModelSelectors(unbaked)), Optional.empty());
        }
    }

    // ---- generators --------------------------------------------------------------------------------------

    /** One model for every state of the block. */
    public static MultiVariantGenerator simple(Block block, MultiVariant model) {
        return MultiVariantGenerator.dispatch(block, model);
    }

    /** One model, turned per state by {@code dispatch}. */
    public static MultiVariantGenerator oriented(Block block, MultiVariant model,
            PropertyDispatch<VariantMutator> dispatch) {
        return MultiVariantGenerator.dispatch(block, model).with(dispatch);
    }

    /** A model chosen per state. */
    public static MultiVariantGenerator perState(Block block, PropertyDispatch<MultiVariant> dispatch) {
        return MultiVariantGenerator.dispatch(block).with(dispatch);
    }

    /** Convenience for the commonest Create block: an authored model turned by its axis. */
    public static MultiVariantGenerator axisBlock(Block block, MultiVariant model) {
        return oriented(block, model, byAxis());
    }

    /** Convenience: an authored model turned to a horizontal facing. */
    public static MultiVariantGenerator horizontalBlock(Block block, MultiVariant model) {
        return oriented(block, model, byHorizontalFacing());
    }

    /** Convenience: an authored model turned to a full facing. */
    public static MultiVariantGenerator directionalBlock(Block block, MultiVariant model) {
        return oriented(block, model, byFacing());
    }

    /** The axis a model is turned by, when the caller has the state rather than the property. */
    public static Axis axisOf(Direction facing) {
        return facing.getAxis();
    }
}
