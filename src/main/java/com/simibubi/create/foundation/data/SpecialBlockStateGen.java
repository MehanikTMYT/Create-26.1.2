package com.simibubi.create.foundation.data;

import com.simibubi.create.foundation.data.CreateOrientation.Rotation;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A block whose model is chosen and turned per state.
 *
 * <p>The shape is unchanged from 1.21.1 - a subclass says which model a state uses and how far it is turned, and
 * this class walks the states. What changed underneath is everything else: the provider is now
 * {@link RegistrateBlockModelGenerator}, a model is a {@link MultiVariant} rather than a model-file handle, and
 * the per-state walk goes through {@link CreateBlockStateModels#forEachState} because 26.1.2's own dispatch is
 * typed by property arity and cannot express "every property except these".
 */
public abstract class SpecialBlockStateGen {

	protected Property<?>[] getIgnoredProperties() {
		return new Property<?>[0];
	}

	// PORT(26.1): exact-type overload, see AssetLookup#partialBaseModel(DataGenContext, CreateBlockstateProvider, String...).
	public final <T extends Block> void generate(DataGenContext<Block, T> ctx, CreateBlockstateProvider prov) {
		generate(ctx, (RegistrateBlockModelGenerator) prov);
	}

	public final <T extends Block> void generate(DataGenContext<Block, T> ctx, RegistrateBlockModelGenerator prov) {
		prov.blockStateOutput.accept(CreateBlockStateModels.forEachState(ctx.getEntry(),
			state -> getModel(ctx, prov, state)
				.with(CreateBlockStateModels.rotate(new Rotation(
					// The modulo is kept: subclasses return negative angles, and the platform now refuses
					// anything that is not a right angle rather than normalising it silently.
					Math.floorMod(getXRotation(state), 360),
					Math.floorMod(getYRotation(state), 360)))),
			getIgnoredProperties()));
	}

	protected int horizontalAngle(Direction direction) {
		if (direction.getAxis()
			.isVertical())
			return 0;
		return (int) direction.toYRot();
	}

	protected abstract int getXRotation(BlockState state);

	protected abstract int getYRotation(BlockState state);

	public abstract <T extends Block> MultiVariant getModel(DataGenContext<Block, T> ctx,
		RegistrateBlockModelGenerator prov, BlockState state);

}
