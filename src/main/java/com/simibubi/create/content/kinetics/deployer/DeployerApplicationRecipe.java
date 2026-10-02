package com.simibubi.create.content.kinetics.deployer;

import com.simibubi.create.foundation.recipe.RecipeData;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.AllTags.AllItemTags;
import com.simibubi.create.compat.recipeViewerCommon.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class DeployerApplicationRecipe extends ItemApplicationRecipe implements IAssemblyRecipe {

	public DeployerApplicationRecipe(ItemApplicationRecipeParams params) {
		super(AllRecipeTypes.DEPLOYING, params);
	}

	@Override
	protected int getMaxOutputCount() {
		return 4;
	}

	public static RecipeHolder<DeployerApplicationRecipe> convert(RecipeHolder<?> sandpaperRecipe) {
		Identifier id = Identifier.fromNamespaceAndPath(
			sandpaperRecipe.id().identifier().getNamespace(),
			sandpaperRecipe.id().identifier().getPath() + "_using_deployer"
		);
		ResourceKey<Recipe<?>> recipeKey = ResourceKey.create(Registries.RECIPE, id);
		DeployerApplicationRecipe recipe = new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, id)
				.require(RecipeData.ingredients(sandpaperRecipe.value()).get(0))
				.require(AllItemTags.SANDPAPER.tag)
				.output(RecipeData.result(sandpaperRecipe.value()))
				.build();

		return new RecipeHolder<>(recipeKey, recipe);
	}

	@Override
	public void addAssemblyIngredients(List<Ingredient> list) {
		list.add(ingredients.get(1));
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public Component getDescriptionForAssembly() {
		ItemStack[] matchingStacks = ItemHelper.stacks(ingredients.get(1));
		if (matchingStacks.length == 0) {
			return Component.literal("Invalid");
		}
		return CreateLang.translateDirect("recipe.assembly.deploying_item",
			Component.translatable(matchingStacks[0].getItem().getDescriptionId()).getString());
	}

	@Override
	public void addRequiredMachines(Set<ItemLike> list) {
		list.add(AllBlocks.DEPLOYER.get());
	}

	@Override
	public Supplier<Supplier<SequencedAssemblySubCategory>> getJEISubCategory() {
		return () -> SequencedAssemblySubCategory.AssemblyDeploying::new;
	}

}
