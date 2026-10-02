package com.simibubi.create.compat.recipeViewerCommon.category;

import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeLayoutBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRole;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import com.simibubi.create.foundation.capability.CreateCapabilities;
import java.util.Arrays;
import java.util.Collection;
import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.Create;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedSpout;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.item.ItemHelper;

import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

@ParametersAreNonnullByDefault
public class SpoutCategory extends CreateRecipeCategory<FillingRecipe> {

	private final AnimatedSpout spout = new AnimatedSpout();

	public SpoutCategory(Info<FillingRecipe> info) {
		super(info);
	}

	/**
	 * Filling recipes generated from the recipe viewer's item and fluid lists (potions, fluid containers).
	 * PORT(26.1): takes the viewer's stack lists instead of JEI's ingredient manager; potion recipes get an id per
	 * item stack, as recipe viewers key recipes by id.
	 */
	public static void consumeRecipes(Consumer<RecipeHolder<FillingRecipe>> consumer, Collection<ItemStack> itemStacks,
									  Collection<FluidStack> fluidStacks) {
		int potionIndex = 0;
		for (ItemStack stack : itemStacks) {
			if (PotionFluidHandler.isPotionItem(stack)) {
				FluidStack fluidFromPotionItem = PotionFluidHandler.getFluidFromPotionItem(stack);
				Ingredient bottle = Ingredient.of(Items.GLASS_BOTTLE);
				Identifier id = Create.asResource("potions/" + RegisteredObjectsHelper.getKeyOrThrow(stack.getItem()).getPath()
					+ "_" + potionIndex++);
				SizedFluidIngredient fluidIngredient = new SizedFluidIngredient(
					DataComponentFluidIngredient.of(false, fluidFromPotionItem), fluidFromPotionItem.getAmount());
				FillingRecipe recipe = new StandardProcessingRecipe.Builder<>(FillingRecipe::new, id)
						.withItemIngredients(bottle)
					.withFluidIngredients(fluidIngredient)
						.withSingleItemOutput(stack)
						.build();
				consumer.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe));
				continue;
			}

			IFluidHandlerItem capability = CreateCapabilities.fluidHandler(stack);
			if (capability == null)
				continue;

			int numTanks = capability.getTanks();
			FluidStack existingFluid = numTanks == 1 ? capability.getFluidInTank(0) : FluidStack.EMPTY;

			for (FluidStack fluidStack : fluidStacks) {
				// Hoist the fluid equality check to avoid the work of copying the stack + populating capabilities
				// when most fluids will not match
				if (numTanks == 1 && (!existingFluid.isEmpty() && !FluidStack.isSameFluidSameComponents(existingFluid, fluidStack)))
					continue;

				ItemStack copy = stack.copy();
				IFluidHandlerItem fhi = CreateCapabilities.fluidHandler(copy);
				if (fhi != null) {
					if (!GenericItemFilling.isFluidHandlerValid(copy, fhi))
						continue;
					FluidStack fluidCopy = fluidStack.copy();
					fluidCopy.setAmount(1000);
					fhi.fill(fluidCopy, FluidAction.EXECUTE);
					ItemStack container = fhi.getContainer();
					if (ItemHelper.sameItem(container, copy))
						continue;
					if (container.isEmpty())
						continue;

					Ingredient bucket = Ingredient.of(stack.getItem());
					Identifier itemName = RegisteredObjectsHelper.getKeyOrThrow(stack.getItem());
					Identifier fluidName = RegisteredObjectsHelper.getKeyOrThrow(fluidCopy.getFluid());
					Identifier id = Create.asResource("fill_" + itemName.getNamespace() + "_" + itemName.getPath()
							+ "_with_" + fluidName.getNamespace() + "_" + fluidName.getPath());
					SizedFluidIngredient fluidIngredient = new SizedFluidIngredient(
						DataComponentFluidIngredient.of(false, fluidCopy), fluidCopy.getAmount());
					FillingRecipe recipe = new StandardProcessingRecipe.Builder<>(FillingRecipe::new, id)
							.withItemIngredients(bucket)
						.withFluidIngredients(fluidIngredient)
							.withSingleItemOutput(container)
							.build();
					consumer.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe));
				}
			}
		}
	}

	@Override
	public void setRecipe(RecipeLayoutBuilder builder, FillingRecipe recipe) {
		builder
				.addSlot(SlotRole.INPUT, 27, 51)
				.setBackground(getRenderedSlot(), -1, -1)
				.addIngredients(recipe.getIngredients().get(0));

		addFluidSlot(builder, 27, 32, recipe.getRequiredFluid());

		builder
				.addSlot(SlotRole.OUTPUT, 132, 51)
				.setBackground(getRenderedSlot(), -1, -1)
				.addItemStack(getResultItem(recipe));
	}

	@Override
	public void draw(FillingRecipe recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
		AllGuiTextures.JEI_SHADOW.render(graphics, 62, 57);
		AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 126, 29);
		spout.withFluids(Arrays.asList(FluidHelper.stacks(recipe.getRequiredFluid())))
			.draw(graphics, getBackground().getWidth() / 2 - 13, 22);
	}

}
