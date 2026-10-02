package com.simibubi.create.compat.recipeViewerCommon.category;

import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeLayoutBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeSlotBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRole;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotTooltipCallback;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotTooltip;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotView;
import com.simibubi.create.foundation.recipe.RecipeData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.annotation.ParametersAreNonnullByDefault;


import com.simibubi.create.AllFluids;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.Create;
import com.simibubi.create.compat.recipeViewerCommon.RecipeViewerRecipes;
import com.simibubi.create.compat.recipeViewerCommon.DoubleItemIcon;
import com.simibubi.create.compat.recipeViewerCommon.EmptyBackground;
import com.simibubi.create.compat.recipeViewerCommon.ItemIcon;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import com.simibubi.create.foundation.utility.CreateLang;

import net.createmod.catnip.api.config.ConfigBase.ConfigBool;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.ItemLike;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * One of Create's recipe categories, described independently of the recipe viewer: its slots through
 * {@link RecipeLayoutBuilder}, its decoration through {@link #draw}, its recipes and catalysts through the builder.
 *
 * <p>PORT(26.1): Create used to implement JEI's {@code IRecipeCategory} here. JEI was replaced by EMI (the recipe viewer
 * the rest of the 26.1 mod set uses), so the category keeps JEI's layout vocabulary as Create's own small API and
 * {@code compat/emi} turns it into EMI recipes. Positions, textures and tooltips are unchanged.
 */
@ParametersAreNonnullByDefault
public abstract class CreateRecipeCategory<T extends Recipe<?>> {
	private static final GuiDrawable BASIC_SLOT = asDrawable(AllGuiTextures.JEI_SLOT);
	private static final GuiDrawable CHANCE_SLOT = asDrawable(AllGuiTextures.JEI_CHANCE_SLOT);

	protected final Identifier id;
	protected final Component title;
	protected final GuiDrawable background;
	protected final GuiDrawable icon;

	private final Supplier<List<RecipeHolder<T>>> recipes;
	private final List<Supplier<? extends ItemStack>> catalysts;

	public CreateRecipeCategory(Info<T> info) {
		this.id = info.id();
		this.title = info.title();
		this.background = info.background();
		this.icon = info.icon();
		this.recipes = info.recipes();
		this.catalysts = info.catalysts();
	}

	public Identifier getId() {
		return id;
	}

	public Component getTitle() {
		return title;
	}

	public int getWidth() {
		return background.getWidth();
	}

	public int getHeight() {
		return background.getHeight();
	}

	public GuiDrawable getBackground() {
		return background;
	}

	public GuiDrawable getIcon() {
		return icon;
	}

	public void setRecipe(RecipeLayoutBuilder builder, RecipeHolder<T> holder) {
		setRecipe(builder, holder.value());
	}

	public void draw(RecipeHolder<T> holder, GuiGraphicsExtractor gui, double mouseX, double mouseY) {
		background.draw(gui, 0, 0);
		draw(holder.value(), gui, mouseX, mouseY);
	}

	public List<Component> getTooltip(RecipeHolder<T> holder, double mouseX, double mouseY) {
		return getTooltipStrings(holder.value(), mouseX, mouseY);
	}

	protected abstract void setRecipe(RecipeLayoutBuilder builder, T recipe);

	protected abstract void draw(T recipe, GuiGraphicsExtractor gui, double mouseX, double mouseY);

	protected List<Component> getTooltipStrings(T recipe, double mouseX, double mouseY) {
		return List.of();
	}

	/** The category's recipes, collected now (the recipe viewer calls this when it reloads). */
	public List<RecipeHolder<T>> getRecipes() {
		return recipes.get();
	}

	public List<ItemStack> getCatalysts() {
		return catalysts.stream()
			.<ItemStack>map(Supplier::get)
			.toList();
	}

	public static GuiDrawable getRenderedSlot() {
		return BASIC_SLOT;
	}

	public static GuiDrawable getRenderedSlot(ProcessingOutput output) {
		return getRenderedSlot(output.getChance());
	}

	public static GuiDrawable getRenderedSlot(float chance) {
		if (chance == 1)
			return BASIC_SLOT;

		return CHANCE_SLOT;
	}

	public static ItemStack getResultItem(Recipe<?> recipe) {
		return RecipeData.result(recipe);
	}

	public static SlotTooltipCallback addStochasticTooltip(ProcessingOutput output) {
		return (view, tooltip) -> {
			float chance = output.getChance();
			if (chance != 1)
				tooltip.add(CreateLang.translateDirect("recipe.processing.chance", chance < 0.01 ? "<1" : (int) (chance * 100))
					.withStyle(ChatFormatting.GOLD));
		};
	}

	public static RecipeSlotBuilder addFluidSlot(RecipeLayoutBuilder builder, int x, int y, SizedFluidIngredient ingredient) {
		return builder.addSlot(SlotRole.INPUT, x, y)
			.setBackground(getRenderedSlot(), -1, -1)
			.addFluidIngredient(ingredient)
			.addRichTooltipCallback(CreateRecipeCategory::addPotionTooltip);
	}

	public static RecipeSlotBuilder addFluidSlot(RecipeLayoutBuilder builder, int x, int y, FluidStack stack) {
		return builder.addSlot(SlotRole.OUTPUT, x, y)
			.setBackground(getRenderedSlot(), -1, -1)
			.addFluidStack(stack)
			.addRichTooltipCallback(CreateRecipeCategory::addPotionTooltip);
	}

	private static void addPotionTooltip(SlotView view, SlotTooltip tooltip) {
		Optional<FluidStack> displayed = view.getDisplayedFluid();
		if (displayed.isEmpty())
			return;

		FluidStack fluidStack = displayed.get();

		if (fluidStack.getFluid().isSame(AllFluids.POTION.get())) {
			List<Component> potionTooltip = new ArrayList<>();
			PotionFluidHandler.addPotionTooltip(fluidStack, potionTooltip::add, 1);
			// append after item name
			tooltip.insertAfterName(potionTooltip);
		}
	}

	public static void insertTooltipAfterName(SlotTooltip tooltip, Component line) {
		tooltip.insertAfterName(line);
	}

	/**
	 * The stack a slot showing {@code stacks} displays right now. Recipe viewers cycle multi-stack slots once a second;
	 * drawing code that depends on a slot's content (e.g. the block an item application targets) follows the same clock.
	 */
	public static ItemStack cycled(List<ItemStack> stacks) {
		if (stacks.isEmpty())
			return ItemStack.EMPTY;
		return stacks.get((int) (System.currentTimeMillis() / 1000 % stacks.size()));
	}

	public static GuiDrawable asDrawable(AllGuiTextures texture) {
		return new GuiDrawable() {
			@Override
			public int getWidth() {
				return texture.getWidth();
			}

			@Override
			public int getHeight() {
				return texture.getHeight();
			}

			@Override
			public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
				texture.render(graphics, xOffset, yOffset);
			}
		};
	}

	public record Info<T extends Recipe<?>>(Identifier id, Component title, GuiDrawable background,
											GuiDrawable icon, Supplier<List<RecipeHolder<T>>> recipes,
											List<Supplier<? extends ItemStack>> catalysts) {
	}

	public interface Factory<T extends Recipe<?>> {
		CreateRecipeCategory<T> create(Info<T> info);
	}

	public static class Builder<T extends Recipe<? extends RecipeInput>> {
		private final Class<? extends T> recipeClass;
		private Supplier<Boolean> config = () -> true;

		private GuiDrawable background;
		private GuiDrawable icon;

		private final List<Consumer<List<RecipeHolder<T>>>> recipeListConsumers = new ArrayList<>();
		private final List<Supplier<? extends ItemStack>> catalysts = new ArrayList<>();

		public Builder(Class<? extends T> recipeClass) {
			this.recipeClass = recipeClass;
		}

		public Builder<T> enableWhen(Supplier<Boolean> predicate) {
			this.config = predicate;
			return this;
		}

		public Builder<T> enableWhen(ConfigBool configValue) {
			config = configValue::get;
			return this;
		}

		public Builder<T> addRecipeListConsumer(Consumer<List<RecipeHolder<T>>> consumer) {
			recipeListConsumers.add(consumer);
			return this;
		}

		public Builder<T> addRecipes(Supplier<Collection<? extends RecipeHolder<T>>> collection) {
			return addRecipeListConsumer(recipes -> recipes.addAll(collection.get()));
		}

		public Builder<T> addAllRecipesIf(Predicate<RecipeHolder<T>> pred) {
			return addRecipeListConsumer(recipes -> consumeAllRecipesOfType(recipe -> {
				if (pred.test(recipe)) recipes.add(recipe);
			}));
		}

		public Builder<T> addAllRecipesIf(Predicate<RecipeHolder<?>> pred, Function<RecipeHolder<?>, RecipeHolder<T>> converter) {
			return addRecipeListConsumer(recipes -> RecipeViewerRecipes.consumeAllRecipes(recipe -> {
				if (pred.test(recipe)) {
					recipes.add(converter.apply(recipe));
				}
			}));
		}

		public Builder<T> addTypedRecipes(IRecipeTypeInfo recipeTypeEntry) {
			return addTypedRecipes(recipeTypeEntry::getType);
		}

		public <I extends RecipeInput, R extends Recipe<I>> Builder<T> addTypedRecipes(Supplier<net.minecraft.world.item.crafting.RecipeType<R>> recipeType) {
			return addRecipeListConsumer(recipes -> RecipeViewerRecipes.<T>consumeTypedRecipes(recipe -> {
				if (recipeClass.isInstance(recipe.value()))
					//noinspection unchecked - checked by if statement above
					recipes.add((RecipeHolder<T>) recipe);
			}, recipeType.get()));
		}

		public Builder<T> addTypedRecipes(Supplier<net.minecraft.world.item.crafting.RecipeType<T>> recipeType, Function<RecipeHolder<?>, RecipeHolder<T>> converter) {
			return addRecipeListConsumer(recipes -> RecipeViewerRecipes.<T>consumeTypedRecipes(recipe -> recipes.add(converter.apply(
				recipe)), recipeType.get()));
		}

		public Builder<T> addTypedRecipesIf(Supplier<net.minecraft.world.item.crafting.RecipeType<? extends T>> recipeType, Predicate<RecipeHolder<?>> pred) {
			return addRecipeListConsumer(recipes -> consumeTypedRecipesTyped(recipe -> {
				if (pred.test(recipe)) {
					recipes.add(recipe);
				}
			}, recipeType.get()));
		}

		public Builder<T> addTypedRecipesExcluding(
			Supplier<net.minecraft.world.item.crafting.RecipeType<? extends T>> recipeType, Supplier<net.minecraft.world.item.crafting.RecipeType<? extends T>> excluded
		) {
			return addRecipeListConsumer(recipes -> {
				List<RecipeHolder<?>> excludedRecipes = RecipeViewerRecipes.getTypedRecipes(excluded.get());
				consumeTypedRecipesTyped(recipe -> {
					for (RecipeHolder<?> excludedRecipe : excludedRecipes) {
						if (RecipeViewerRecipes.doInputsMatch(recipe.value(), excludedRecipe.value())) {
							return;
						}
					}
					recipes.add(recipe);
				}, recipeType.get());
			});
		}

		public Builder<T> removeRecipes(Supplier<net.minecraft.world.item.crafting.RecipeType<? extends T>> recipeType) {
			return addRecipeListConsumer(recipes -> {
				List<RecipeHolder<?>> excludedRecipes = RecipeViewerRecipes.getTypedRecipes(recipeType.get());
				recipes.removeIf(recipe -> {
					for (RecipeHolder<?> excludedRecipe : excludedRecipes) {
						if (RecipeViewerRecipes.doInputsMatch(recipe.value(), excludedRecipe.value()) &&
							RecipeViewerRecipes.doOutputsMatch(recipe.value(), excludedRecipe.value())) return true;
					}
					return false;
				});
			});
		}

		public Builder<T> removeNonAutomation() {
			return addRecipeListConsumer(recipes -> recipes.removeIf(AllRecipeTypes.CAN_BE_AUTOMATED.negate()));
		}

		public Builder<T> catalystStack(Supplier<ItemStack> supplier) {
			catalysts.add(supplier);
			return this;
		}

		public Builder<T> catalyst(Supplier<ItemLike> supplier) {
			return catalystStack(() -> new ItemStack(supplier.get().asItem()));
		}

		public Builder<T> icon(GuiDrawable icon) {
			this.icon = icon;
			return this;
		}

		public Builder<T> itemIcon(ItemLike item) {
			icon(new ItemIcon(() -> new ItemStack(item)));
			return this;
		}

		public Builder<T> doubleItemIcon(ItemLike item1, ItemLike item2) {
			icon(new DoubleItemIcon(() -> new ItemStack(item1), () -> new ItemStack(item2)));
			return this;
		}

		public Builder<T> background(GuiDrawable background) {
			this.background = background;
			return this;
		}

		public Builder<T> emptyBackground(int width, int height) {
			background(new EmptyBackground(width, height));
			return this;
		}

		public CreateRecipeCategory<T> build(String name, Factory<T> factory) {
			return build(Create.asResource(name), factory);
		}

		public CreateRecipeCategory<T> build(Identifier id, Factory<T> factory) {
			Supplier<List<RecipeHolder<T>>> recipesSupplier;
			if (config.get()) {
				recipesSupplier = () -> {
					List<RecipeHolder<T>> recipes = new ArrayList<>();
					for (Consumer<List<RecipeHolder<T>>> consumer : recipeListConsumers) {consumer.accept(recipes);}
					return recipes;
				};
			} else {
				recipesSupplier = Collections::emptyList;
			}

			Info<T> info = new Info<>(
				id,
				Component.translatable(id.getNamespace() + ".recipe." + id.getPath()),
				background,
				icon,
				recipesSupplier,
				catalysts
			);
			return factory.create(info);
		}

		private void consumeAllRecipesOfType(Consumer<RecipeHolder<T>> consumer) {
			RecipeViewerRecipes.consumeAllRecipes(recipeHolder -> {
				if (recipeClass.isInstance(recipeHolder.value())) {
					//noinspection unchecked - this is checked by the if statement
					consumer.accept((RecipeHolder<T>) recipeHolder);
				}
			});
		}

		private void consumeTypedRecipesTyped(Consumer<RecipeHolder<T>> consumer, net.minecraft.world.item.crafting.RecipeType<?> type) {
			RecipeViewerRecipes.consumeTypedRecipes(recipeHolder -> {
				if (recipeClass.isInstance(recipeHolder.value())) {
					//noinspection unchecked - this is checked by the if statement
					consumer.accept((RecipeHolder<T>) recipeHolder);
				}
			}, type);
		}
	}
}
