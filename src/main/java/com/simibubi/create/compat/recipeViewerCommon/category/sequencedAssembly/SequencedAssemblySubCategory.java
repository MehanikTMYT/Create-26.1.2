package com.simibubi.create.compat.recipeViewerCommon.category.sequencedAssembly;

import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeLayoutBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeSlotBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRole;
import com.simibubi.create.foundation.fluid.FluidHelper;
import java.util.Arrays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.compat.recipeViewerCommon.category.CreateRecipeCategory;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedDeployer;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedPress;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedSaw;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedSpout;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.joml.Matrix3x2fStack;

public abstract class SequencedAssemblySubCategory {

	private final int width;

	public SequencedAssemblySubCategory(int width) {
		this.width = width;
	}

	public int getWidth() {
		return width;
	}

	public void setRecipe(RecipeLayoutBuilder builder, SequencedRecipe<?> recipe, int x) {}

	public abstract void draw(SequencedRecipe<?> recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY, int index);

	public static class AssemblyPressing extends SequencedAssemblySubCategory {

		AnimatedPress press;

		public AssemblyPressing() {
			super(25);
			press = new AnimatedPress(false);
		}

		@Override
		public void draw(SequencedRecipe<?> recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY, int index) {
			Matrix3x2fStack ms = graphics.pose();
			press.offset = index;
			ms.pushMatrix();
			ms.translate(-5, 50);
			ms.scale(.6f, .6f);
			press.draw(graphics, getWidth() / 2, 0);
			ms.popMatrix();
		}

	}

	public static class AssemblySpouting extends SequencedAssemblySubCategory {

		AnimatedSpout spout;

		public AssemblySpouting() {
			super(25);
			spout = new AnimatedSpout();
		}

		@Override
		public void setRecipe(RecipeLayoutBuilder builder, SequencedRecipe<?> recipe, int x) {
			SizedFluidIngredient fluidIngredient = recipe.getRecipe()
					.getFluidIngredients()
					.get(0);

			CreateRecipeCategory.addFluidSlot(builder, x + 4, 15, fluidIngredient);
		}

		@Override
		public void draw(SequencedRecipe<?> recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY, int index) {
			Matrix3x2fStack ms = graphics.pose();
			spout.offset = index;
			ms.pushMatrix();
			ms.translate(-7, 50);
			ms.scale(.75f, .75f);
			spout.withFluids(Arrays.asList(FluidHelper.stacks(recipe.getRecipe()
					.getFluidIngredients()
					.get(0))))
				.draw(graphics, getWidth() / 2, 0);
			ms.popMatrix();
		}

	}

	public static class AssemblyDeploying extends SequencedAssemblySubCategory {

		AnimatedDeployer deployer;

		public AssemblyDeploying() {
			super(25);
			deployer = new AnimatedDeployer();
		}

		@Override
		public void setRecipe(RecipeLayoutBuilder builder, SequencedRecipe<?> recipe, int x) {
			RecipeSlotBuilder slot = builder
					.addSlot(SlotRole.INPUT, x + 4, 15)
					.setBackground(CreateRecipeCategory.getRenderedSlot(), -1, -1)
					.addIngredients(recipe.getRecipe().getIngredients().get(1));

			if (recipe.getAsAssemblyRecipe() instanceof DeployerApplicationRecipe deployerRecipe && deployerRecipe.shouldKeepHeldItem()) {
				slot.addRichTooltipCallback(
						(recipeSlotView, tooltip) -> CreateRecipeCategory.insertTooltipAfterName(tooltip, CreateLang.translateDirect("recipe.deploying.not_consumed").withStyle(ChatFormatting.GOLD))
				);
			}
		}

		@Override
		public void draw(SequencedRecipe<?> recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY, int index) {
			Matrix3x2fStack ms = graphics.pose();
			deployer.offset = index;
			ms.pushMatrix();
			ms.translate(-7, 50);
			ms.scale(.75f, .75f);
			deployer.draw(graphics, getWidth() / 2, 0);
			ms.popMatrix();
		}

	}

	public static class AssemblyCutting extends SequencedAssemblySubCategory {

		AnimatedSaw saw;

		public AssemblyCutting() {
			super(25);
			saw = new AnimatedSaw();
		}

		@Override
		public void draw(SequencedRecipe<?> recipe, GuiGraphicsExtractor graphics, double mouseX, double mouseY, int index) {
			Matrix3x2fStack ms = graphics.pose();
			ms.pushMatrix();
			ms.translate(0, 51.5f);
			ms.scale(.6f, .6f);
			saw.draw(graphics, getWidth() / 2, 30);
			ms.popMatrix();
		}

	}

}
