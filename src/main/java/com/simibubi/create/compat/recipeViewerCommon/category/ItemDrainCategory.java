package com.simibubi.create.compat.recipeViewerCommon.category;

import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeLayoutBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRole;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import com.simibubi.create.foundation.capability.CreateCapabilities;
import java.util.Collection;
import java.util.function.Consumer;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.Create;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedItemDrain;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe.Builder;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.item.ItemHelper;

import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

@ParametersAreNonnullByDefault
public class ItemDrainCategory extends CreateRecipeCategory<EmptyingRecipe> {

	private final AnimatedItemDrain drain = new AnimatedItemDrain();

	public ItemDrainCategory(Info<EmptyingRecipe> info) {
		super(info);
	}

	/**
	 * Emptying recipes generated from the recipe viewer's item list (potions, fluid containers).
	 * PORT(26.1): takes the viewer's item list instead of JEI's ingredient manager; potion recipes get an id per item
	 * stack, as recipe viewers key recipes by id.
	 */
	public static void consumeRecipes(Consumer<RecipeHolder<EmptyingRecipe>> consumer, Collection<ItemStack> itemStacks) {
		int potionIndex = 0;
		ObjectOpenCustomHashSet<ItemStack> emptiedItems = new ObjectOpenCustomHashSet<>(ItemStackLinkedSet.TYPE_AND_TAG);
		for (ItemStack stack : itemStacks) {
			if (PotionFluidHandler.isPotionItem(stack)) {
				FluidStack fluidFromPotionItem = PotionFluidHandler.getFluidFromPotionItem(stack);
				Ingredient potion = Ingredient.of(stack.getItem());
				Identifier id = Create.asResource("potions/" + RegisteredObjectsHelper.getKeyOrThrow(stack.getItem()).getPath()
					+ "_" + potionIndex++);
				EmptyingRecipe recipe = new StandardProcessingRecipe.Builder<>(EmptyingRecipe::new, id)
						.withItemIngredients(potion)
						.withFluidOutputs(fluidFromPotionItem)
						.withSingleItemOutput(new ItemStack(Items.GLASS_BOTTLE))
						.build();
				consumer.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe));
				continue;
			}

			IFluidHandlerItem capability = CreateCapabilities.fluidHandler(stack);
			if (capability == null)
				continue;

			ItemStack copy = stack.copy();
			capability = CreateCapabilities.fluidHandler(copy);
			FluidStack extracted = capability.drain(1000, FluidAction.EXECUTE);
			ItemStack result = capability.getContainer();
			if (extracted.isEmpty())
				continue;
			if (result.isEmpty())
				continue;

			// There can be a lot of duplicate empty tanks (e.g. from emptying tanks with different fluids). Merge
			// them to reduce memory usage. If the item is exactly the same as the input, just use the input stack
			// instead of the copy.
			result = ItemHelper.sameItem(stack, result) ? stack : emptiedItems.addOrGet(result);

			Ingredient ingredient = Ingredient.of(stack.getItem());
			Identifier itemName = RegisteredObjectsHelper.getKeyOrThrow(stack.getItem());
			Identifier fluidName = RegisteredObjectsHelper.getKeyOrThrow(extracted.getFluid());

			Identifier id = Create.asResource("empty_" + itemName.getNamespace() + "_" + itemName.getPath() + "_of_"
					+ fluidName.getNamespace() + "_" + fluidName.getPath());
			EmptyingRecipe recipe = new StandardProcessingRecipe.Builder<>(EmptyingRecipe::new, id)
					.withItemIngredients(ingredient)
					.withFluidOutputs(extracted)
					.withSingleItemOutput(result)
					.build();
			consumer.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, id), recipe));
		}
	}

	@Override
	public void setRecipe(RecipeLayoutBuilder builder, EmptyingRecipe recipe) {
		builder
				.addSlot(SlotRole.INPUT, 27, 8)
				.setBackground(getRenderedSlot(), -1, -1)
				.addIngredients(recipe.getIngredients().get(0));

		addFluidSlot(builder, 132, 8, recipe.getResultingFluid());

		builder
				.addSlot(SlotRole.OUTPUT, 132, 27)
				.setBackground(getRenderedSlot(), -1, -1)
				.addItemStack(getResultItem(recipe));
	}

	@Override
	public void draw(EmptyingRecipe recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
		AllGuiTextures.JEI_SHADOW.render(graphics, 62, 37);
		AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 73, 4);
		drain.withFluid(recipe.getResultingFluid())
			.draw(graphics, getBackground().getWidth() / 2 - 13, 40);
	}

}
