package com.simibubi.create.foundation.codec;

import net.neoforged.neoforge.fluids.crafting.FluidIngredientType;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.serialization.MapCodec;
import java.util.function.Function;

import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.foundation.fluid.FluidIngredientOld;
import com.simibubi.create.foundation.item.ItemSlots;

import net.minecraft.util.ExtraCodecs;

import net.neoforged.neoforge.common.util.NeoForgeExtraCodecs;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class CreateCodecs {
	public static final Codec<Integer> INT_STR = Codec.STRING.comapFlatMap(
		string -> {
			try {
				return DataResult.success(Integer.parseInt(string));
			} catch (NumberFormatException ignored) {
				return DataResult.error(() -> "Not an integer: " + string);
			}
		},
		String::valueOf
	);

	public static final Codec<ItemStackHandler> ITEM_STACK_HANDLER = Codec.lazyInitialized(() -> ItemSlots.CODEC.xmap(
		slots -> slots.toHandler(ItemStackHandler::new), ItemSlots::fromHandler
	));

	public static Codec<Integer> boundedIntStr(int min) {
		return INT_STR.validate(i -> i >= min ? DataResult.success(i) : DataResult.error(() -> "Value under minimum of " + min));
	}

	public static final Codec<Double> NON_NEGATIVE_DOUBLE = doubleRangeWithMessage(0, Double.MAX_VALUE,
		i -> "Value must be non-negative: " + i);
	public static final Codec<Double> POSITIVE_DOUBLE = doubleRangeWithMessage(1, Double.MAX_VALUE,
		i -> "Value must be positive: " + i);

	private static Codec<Double> doubleRangeWithMessage(double min, double max, Function<Double, String> errorMessage) {
		return Codec.DOUBLE.validate(i ->
			i.compareTo(min) >= 0 && i.compareTo(max) <= 0 ? DataResult.success(i) : DataResult.error(() ->
				errorMessage.apply(i)
			)
		);
	}

	/**
	 * Reads the NeoForge 1.21 flat sized fluid ingredient ({@code {"type": "neoforge:single", "fluid": ..., "amount": N}},
	 * {@code neoforge:tag} with {@code "tag"}, or any registered fluid ingredient type's own fields).
	 *
	 * <p>PORT(26.1): NeoForge's fluid ingredients are vanilla-style now - plain fluids and tags are a
	 * {@code SimpleFluidIngredient} written as an id, {@code #tag} or list, custom types dispatch on
	 * {@code neoforge:ingredient_type}, and sizing wraps the ingredient ({@link SizedFluidIngredient#CODEC}). Create writes
	 * that form; this keeps 1.21-format recipe JSON (Create's own datapacks and addons') loading. Decode only.
	 */
	public static final Codec<SizedFluidIngredient> FLAT_SIZED_FLUID_INGREDIENT_WITH_TYPE = Codec.STRING.dispatch("type",
		ingredient -> "unsupported", CreateCodecs::legacyFlatFluidIngredient);

	private static MapCodec<SizedFluidIngredient> legacyFlatFluidIngredient(String type) {
		MapCodec<Integer> amount = NeoForgeExtraCodecs.optionalFieldAlwaysWrite(ExtraCodecs.POSITIVE_INT, "amount", 1000);
		return switch (type) {
			case "neoforge:single" -> RecordCodecBuilder.mapCodec(i -> i.group(
				BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(s -> null),
				amount.forGetter(SizedFluidIngredient::amount)
			).apply(i, (fluid, n) -> new SizedFluidIngredient(FluidIngredient.of(fluid), n)));
			// The tag is resolved through the decoding RegistryOps (as vanilla's holder-set codecs do): recipes are
			// parsed while a reload's new tags are pending, before they are bound to BuiltInRegistries.FLUID.
			case "neoforge:tag" -> RecordCodecBuilder.mapCodec(i -> i.group(
				RegistryOps.retrieveGetter(Registries.FLUID),
				TagKey.codec(Registries.FLUID).fieldOf("tag").forGetter(s -> null),
				amount.forGetter(SizedFluidIngredient::amount)
			).apply(i, (fluids, tag, n) -> new SizedFluidIngredient(FluidIngredient.of(fluids.getOrThrow(tag)), n)));
			default -> {
				Identifier id = Identifier.tryParse(type);
				FluidIngredientType<?> ingredientType = id == null ? null : NeoForgeRegistries.FLUID_INGREDIENT_TYPES.getValue(id);
				if (ingredientType == null)
					yield MapCodec.unit(() -> {
						throw new IllegalArgumentException("Unknown fluid ingredient type: " + type);
					});
				@SuppressWarnings("unchecked") // decode only: every value it yields is a FluidIngredient
				MapCodec<FluidIngredient> ingredient = (MapCodec<FluidIngredient>) (MapCodec<?>) ingredientType.codec();
				yield RecordCodecBuilder.mapCodec(i -> i.group(
					ingredient.forGetter(s -> null),
					amount.forGetter(SizedFluidIngredient::amount)
				).apply(i, (FluidIngredient fluid, Integer n) -> new SizedFluidIngredient(fluid, n)));
			}
		};
	}

	@ScheduledForRemoval(inVersion = "1.21.1+ Port")
	@Deprecated(since = "6.0.7", forRemoval = true)
	public static Codec<SizedFluidIngredient> SIZED_FLUID_INGREDIENT = Codec.withAlternative(SizedFluidIngredient.CODEC,
		Codec.withAlternative(FLAT_SIZED_FLUID_INGREDIENT_WITH_TYPE, FluidIngredientOld.CODEC));
}
