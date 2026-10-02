package com.simibubi.create.foundation.fluid;

import java.util.Objects;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.foundation.recipe.AllIngredients;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.HolderSetCodec;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredientType;
import net.neoforged.neoforge.fluids.crafting.display.FluidStackSlotDisplay;

/**
 * A fluid ingredient matching fluids with given data components - NeoForge's {@code neoforge:components} with the same
 * fields and matching rules.
 *
 * <p>PORT(26.1): NeoForge's DataComponentFluidIngredient builds FluidStacks in its constructor, i.e. while a recipe is
 * decoded. Datapack recipes are decoded before default data components are bound, so every such recipe fails to load
 * (Create's potion filling recipes did). This one only builds stacks when a display asks for them.
 */
public class ComponentsFluidIngredient extends FluidIngredient {
	public static final MapCodec<ComponentsFluidIngredient> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		HolderSetCodec.create(Registries.FLUID, BuiltInRegistries.FLUID.holderByNameCodec(), false)
			.fieldOf("fluids")
			.forGetter(ComponentsFluidIngredient::fluidSet),
		DataComponentExactPredicate.CODEC.fieldOf("components")
			.forGetter(ComponentsFluidIngredient::components),
		Codec.BOOL.optionalFieldOf("strict", false)
			.forGetter(ComponentsFluidIngredient::isStrict)
	).apply(i, ComponentsFluidIngredient::new));

	private final HolderSet<Fluid> fluids;
	private final DataComponentExactPredicate components;
	private final boolean strict;

	public ComponentsFluidIngredient(HolderSet<Fluid> fluids, DataComponentExactPredicate components, boolean strict) {
		this.fluids = fluids;
		this.components = components;
		this.strict = strict;
	}

	/** Matches the fluid and components of {@code stack} (amount ignored), like DataComponentFluidIngredient.of. */
	public static ComponentsFluidIngredient of(boolean strict, FluidStack stack) {
		return new ComponentsFluidIngredient(HolderSet.direct(stack.typeHolder()),
			DataComponentExactPredicate.allOf(stack.getComponents()), strict);
	}

	private FluidStack[] stacks() {
		return fluids.stream()
			.map(fluid -> new FluidStack(fluid, FluidType.BUCKET_VOLUME, components.asPatch()))
			.toArray(FluidStack[]::new);
	}

	@Override
	public boolean test(FluidStack stack) {
		if (strict) {
			for (FluidStack candidate : stacks())
				if (FluidStack.isSameFluidSameComponents(stack, candidate))
					return true;
			return false;
		}
		return fluids.contains(stack.typeHolder()) && components.test(stack);
	}

	@Override
	protected Stream<Holder<Fluid>> generateFluids() {
		return fluids.stream();
	}

	@Override
	public SlotDisplay display() {
		return new SlotDisplay.Composite(Stream.of(stacks())
			.map(stack -> (SlotDisplay) new FluidStackSlotDisplay(stack))
			.toList());
	}

	@Override
	public boolean isSimple() {
		return false;
	}

	@Override
	public FluidIngredientType<?> getType() {
		return AllIngredients.COMPONENTS_FLUID.get();
	}

	public HolderSet<Fluid> fluidSet() {
		return fluids;
	}

	public DataComponentExactPredicate components() {
		return components;
	}

	public boolean isStrict() {
		return strict;
	}

	@Override
	public int hashCode() {
		return Objects.hash(fluids, components, strict);
	}

	@Override
	public boolean equals(Object obj) {
		return obj == this || obj instanceof ComponentsFluidIngredient other && other.fluids.equals(fluids)
			&& other.components.equals(components) && other.strict == strict;
	}
}
