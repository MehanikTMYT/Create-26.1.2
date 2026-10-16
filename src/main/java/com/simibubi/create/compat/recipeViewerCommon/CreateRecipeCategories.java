package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.compat.recipeViewerCommon.category.BlockCuttingCategory.CondensedBlockCuttingRecipe;
import com.simibubi.create.compat.recipeViewerCommon.category.BlockCuttingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.CreateRecipeCategory.Factory;
import com.simibubi.create.compat.recipeViewerCommon.category.CreateRecipeCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.CrushingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.DeployingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.FanBlastingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.FanHauntingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.FanSmokingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.FanWashingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.ItemApplicationCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.ItemDrainCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.MechanicalCraftingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.MillingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.MixingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.MysteriousItemConversionCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.PackingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.PolishingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.PressingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.ProcessingViaFanCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.SawingCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.SequencedAssemblyCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.SpoutCategory;
import com.simibubi.create.content.equipment.sandPaper.SandPaperPolishingRecipe;
import com.simibubi.create.content.fluids.potion.PotionMixingRecipes;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;
import com.simibubi.create.content.kinetics.fan.processing.HauntingRecipe;
import com.simibubi.create.content.kinetics.fan.processing.SplashingRecipe;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.data.recipe.LogStrippingFakeRecipes;
import com.simibubi.create.foundation.recipe.RecipeData;
import com.simibubi.create.foundation.utility.RecipeGenericsUtil;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Create's recipe categories, as the JEI plugin defined them, for any recipe viewer.
 *
 * <p>PORT(26.1): moved out of the former JEI plugin ({@code CreateJEI#loadCategories}) when JEI was replaced by EMI.
 * The generated spout / drain recipes need the viewer's full item and fluid lists, which it passes in.
 */
@ParametersAreNonnullByDefault
public final class CreateRecipeCategories {
	private CreateRecipeCategories() {}

	@SuppressWarnings("unused")
	public static List<CreateRecipeCategory<?>> create(Supplier<Collection<ItemStack>> itemStacks,
													   Supplier<Collection<FluidStack>> fluidStacks) {
		List<CreateRecipeCategory<?>> categories = new ArrayList<>();

		CreateRecipeCategory<?>

			milling = builder(categories, AbstractCrushingRecipe.class)
			.addTypedRecipes(AllRecipeTypes.MILLING)
			.catalyst(AllBlocks.MILLSTONE::get)
			.doubleItemIcon(AllBlocks.MILLSTONE.get(), AllItems.WHEAT_FLOUR.get())
			.emptyBackground(177, 53)
			.build("milling", MillingCategory::new),

			crushing = builder(categories, AbstractCrushingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.CRUSHING)
				.addTypedRecipesExcluding(AllRecipeTypes.MILLING::getType, AllRecipeTypes.CRUSHING::getType)
				.catalyst(AllBlocks.CRUSHING_WHEEL::get)
				.doubleItemIcon(AllBlocks.CRUSHING_WHEEL.get(), AllItems.CRUSHED_GOLD.get())
				.emptyBackground(177, 100)
				.build("crushing", CrushingCategory::new),

			pressing = builder(categories, PressingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.PRESSING)
				.catalyst(AllBlocks.MECHANICAL_PRESS::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_PRESS.get(), AllItems.IRON_SHEET.get())
				.emptyBackground(177, 70)
				.build("pressing", PressingCategory::new),

			washing = builder(categories, SplashingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.SPLASHING)
				.catalystStack(ProcessingViaFanCategory.getFan("fan_washing"))
				.doubleItemIcon(AllItems.PROPELLER.get(), Items.WATER_BUCKET)
				.emptyBackground(178, 72)
				.build("fan_washing", FanWashingCategory::new),

			smoking = builder(categories, SmokingRecipe.class)
				.addTypedRecipes(() -> RecipeType.SMOKING)
				.removeNonAutomation()
				.catalystStack(ProcessingViaFanCategory.getFan("fan_smoking"))
				.doubleItemIcon(AllItems.PROPELLER.get(), Items.CAMPFIRE)
				.emptyBackground(178, 72)
				.build("fan_smoking", FanSmokingCategory::new),

			blasting = builder(categories, AbstractCookingRecipe.class)
				.addTypedRecipesExcluding(() -> RecipeType.SMELTING, () -> RecipeType.BLASTING)
				.addTypedRecipes(() -> RecipeType.BLASTING)
				.removeRecipes(() -> RecipeType.SMOKING)
				.removeNonAutomation()
				.catalystStack(ProcessingViaFanCategory.getFan("fan_blasting"))
				.doubleItemIcon(AllItems.PROPELLER.get(), Items.LAVA_BUCKET)
				.emptyBackground(178, 72)
				.build("fan_blasting", FanBlastingCategory::new),

			haunting = builder(categories, HauntingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.HAUNTING)
				.catalystStack(ProcessingViaFanCategory.getFan("fan_haunting"))
				.doubleItemIcon(AllItems.PROPELLER.get(), Items.SOUL_CAMPFIRE)
				.emptyBackground(178, 72)
				.build("fan_haunting", FanHauntingCategory::new),

			mixing = builder(categories, BasinRecipe.class)
				.addTypedRecipes(AllRecipeTypes.MIXING)
				.catalyst(AllBlocks.MECHANICAL_MIXER::get)
				.catalyst(AllBlocks.BASIN::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_MIXER.get(), AllBlocks.BASIN.get())
				.emptyBackground(177, 103)
				.build("mixing", MixingCategory::standard),

			autoShapeless = builder(categories, BasinRecipe.class)
				.enableWhen(AllConfigs.server().recipes.allowShapelessInMixer)
				.addAllRecipesIf(r -> r.value() instanceof CraftingRecipe && !(r.value() instanceof ShapedRecipe)
						&& RecipeData.ingredients(r.value())
						.size() > 1
						&& !MechanicalPressBlockEntity.canCompress(r.value()) && !AllRecipeTypes.shouldIgnoreInAutomation(r),
					BasinRecipe::convertShapeless)
				.catalyst(AllBlocks.MECHANICAL_MIXER::get)
				.catalyst(AllBlocks.BASIN::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_MIXER.get(), Items.CRAFTING_TABLE)
				.emptyBackground(177, 85)
				.build("automatic_shapeless", MixingCategory::autoShapeless),

			brewing = builder(categories, BasinRecipe.class)
				.enableWhen(AllConfigs.server().recipes.allowBrewingInMixer)
				.addRecipes(() -> RecipeGenericsUtil.cast(PotionMixingRecipes.createRecipes(CreateClientAccess.level())))
				.catalyst(AllBlocks.MECHANICAL_MIXER::get)
				.catalyst(AllBlocks.BASIN::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_MIXER.get(), Blocks.BREWING_STAND)
				.emptyBackground(177, 103)
				.build("automatic_brewing", MixingCategory::autoBrewing),

			packing = builder(categories, BasinRecipe.class)
				.addTypedRecipes(AllRecipeTypes.COMPACTING)
				.catalyst(AllBlocks.MECHANICAL_PRESS::get)
				.catalyst(AllBlocks.BASIN::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_PRESS.get(), AllBlocks.BASIN.get())
				.emptyBackground(177, 103)
				.build("packing", PackingCategory::standard),

			autoSquare = builder(categories, BasinRecipe.class)
				.enableWhen(AllConfigs.server().recipes.allowShapedSquareInPress)
				.addAllRecipesIf(
					r -> (r.value() instanceof CraftingRecipe) && !(r.value() instanceof MechanicalCraftingRecipe)
						&& MechanicalPressBlockEntity.canCompress(r.value()) && !AllRecipeTypes.shouldIgnoreInAutomation(r),
					BasinRecipe::convertShapeless)
				.catalyst(AllBlocks.MECHANICAL_PRESS::get)
				.catalyst(AllBlocks.BASIN::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_PRESS.get(), Blocks.CRAFTING_TABLE)
				.emptyBackground(177, 85)
				.build("automatic_packing", PackingCategory::autoSquare),

			sawing = builder(categories, CuttingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.CUTTING)
				.catalyst(AllBlocks.MECHANICAL_SAW::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_SAW.get(), Items.OAK_LOG)
				.emptyBackground(177, 70)
				.build("sawing", SawingCategory::new),

			blockCutting = builder(categories, CondensedBlockCuttingRecipe.class)
				.enableWhen(AllConfigs.server().recipes.allowStonecuttingOnSaw)
				.addRecipes(() -> BlockCuttingCategory.condenseRecipes(RecipeViewerRecipes.getTypedRecipesExcluding(RecipeType.STONECUTTING, AllRecipeTypes::shouldIgnoreInAutomation)))
				.catalyst(AllBlocks.MECHANICAL_SAW::get)
				.doubleItemIcon(AllBlocks.MECHANICAL_SAW.get(), Items.STONE_BRICK_STAIRS)
				.emptyBackground(177, 70)
				.build("block_cutting", BlockCuttingCategory::new),

			polishing = builder(categories, SandPaperPolishingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.SANDPAPER_POLISHING)
				.catalyst(AllItems.SAND_PAPER::get)
				.catalyst(AllItems.RED_SAND_PAPER::get)
				.itemIcon(AllItems.SAND_PAPER.get())
				.emptyBackground(177, 55)
				.build("sandpaper_polishing", PolishingCategory::new),

			item_application = builder(categories, ItemApplicationRecipe.class)
				.addTypedRecipes(AllRecipeTypes.ITEM_APPLICATION)
				.addRecipes(() -> RecipeGenericsUtil.cast(LogStrippingFakeRecipes.createRecipes()))
				.itemIcon(AllItems.BRASS_HAND.get())
				.emptyBackground(177, 60)
				.build("item_application", ItemApplicationCategory::new),

			deploying = builder(categories, DeployerApplicationRecipe.class)
				.addTypedRecipes(AllRecipeTypes.DEPLOYING)
				.addTypedRecipes(AllRecipeTypes.SANDPAPER_POLISHING::getType, DeployerApplicationRecipe::convert)
				.addTypedRecipes(AllRecipeTypes.ITEM_APPLICATION::getType, ManualApplicationRecipe::asDeploying)
				.removeNonAutomation()
				.catalyst(AllBlocks.DEPLOYER::get)
				.catalyst(AllBlocks.DEPOT::get)
				.catalyst(AllItems.BELT_CONNECTOR::get)
				.itemIcon(AllBlocks.DEPLOYER.get())
				.emptyBackground(177, 70)
				.build("deploying", DeployingCategory::new),

			spoutFilling = builder(categories, FillingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.FILLING)
				.addRecipeListConsumer(recipes -> SpoutCategory.consumeRecipes(recipes::add, itemStacks.get(), fluidStacks.get()))
				.catalyst(AllBlocks.SPOUT::get)
				.doubleItemIcon(AllBlocks.SPOUT.get(), Items.WATER_BUCKET)
				.emptyBackground(177, 70)
				.build("spout_filling", SpoutCategory::new),

			draining = builder(categories, EmptyingRecipe.class)
				.addRecipeListConsumer(recipes -> ItemDrainCategory.consumeRecipes(recipes::add, itemStacks.get()))
				.addTypedRecipes(AllRecipeTypes.EMPTYING)
				.catalyst(AllBlocks.ITEM_DRAIN::get)
				.doubleItemIcon(AllBlocks.ITEM_DRAIN.get(), Items.WATER_BUCKET)
				.emptyBackground(177, 50)
				.build("draining", ItemDrainCategory::new),

			autoShaped = builder(categories, CraftingRecipe.class)
				.enableWhen(AllConfigs.server().recipes.allowRegularCraftingInCrafter)
				.addAllRecipesIf(r -> r.value() instanceof CraftingRecipe && !(r.value() instanceof ShapedRecipe)
					&& RecipeData.ingredients(r.value())
					.size() == 1
					&& !AllRecipeTypes.shouldIgnoreInAutomation(r))
				.addTypedRecipesIf(() -> RecipeType.CRAFTING,
					recipe -> recipe.value() instanceof ShapedRecipe && !AllRecipeTypes.shouldIgnoreInAutomation(recipe))
				.catalyst(AllBlocks.MECHANICAL_CRAFTER::get)
				.itemIcon(AllBlocks.MECHANICAL_CRAFTER.get())
				.emptyBackground(177, 107)
				.build("automatic_shaped", MechanicalCraftingCategory::new),

			mechanicalCrafting = builder(categories, CraftingRecipe.class)
				.addTypedRecipes(AllRecipeTypes.MECHANICAL_CRAFTING)
				.catalyst(AllBlocks.MECHANICAL_CRAFTER::get)
				.itemIcon(AllBlocks.MECHANICAL_CRAFTER.get())
				.emptyBackground(177, 107)
				.build("mechanical_crafting", MechanicalCraftingCategory::new),

			seqAssembly = builder(categories, SequencedAssemblyRecipe.class)
				.addTypedRecipes(AllRecipeTypes.SEQUENCED_ASSEMBLY)
				.itemIcon(AllItems.PRECISION_MECHANISM.get())
				.emptyBackground(180, 115)
				.build("sequenced_assembly", SequencedAssemblyCategory::new),

			mysteryConversion = builder(categories, ConversionRecipe.class)
				.addRecipes(() -> MysteriousItemConversionCategory.RECIPES)
				.itemIcon(AllBlocks.PECULIAR_BELL.get())
				.emptyBackground(177, 50)
				.build("mystery_conversion", MysteriousItemConversionCategory::new);

		return categories;
	}

	private static <T extends Recipe<? extends RecipeInput>> CategoryBuilder<T> builder(List<CreateRecipeCategory<?>> categories,
																						  Class<T> recipeClass) {
		return new CategoryBuilder<>(categories, recipeClass);
	}

	private static class CategoryBuilder<T extends Recipe<?>> extends CreateRecipeCategory.Builder<T> {
		private final List<CreateRecipeCategory<?>> categories;

		public CategoryBuilder(List<CreateRecipeCategory<?>> categories, Class<? extends T> recipeClass) {
			super(recipeClass);
			this.categories = categories;
		}

		@Override
		public CreateRecipeCategory<T> build(Identifier id, Factory<T> factory) {
			CreateRecipeCategory<T> category = super.build(id, factory);
			categories.add(category);
			return category;
		}
	}
}
