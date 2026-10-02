package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;
import org.joml.Matrix3x2fStack;

public class DoubleItemIcon implements GuiDrawable {

	private Supplier<ItemStack> primarySupplier;
	private Supplier<ItemStack> secondarySupplier;
	private ItemStack primaryStack;
	private ItemStack secondaryStack;

	public DoubleItemIcon(Supplier<ItemStack> primary, Supplier<ItemStack> secondary) {
		this.primarySupplier = primary;
		this.secondarySupplier = secondary;
	}

	@Override
	public int getWidth() {
		return 18;
	}

	@Override
	public int getHeight() {
		return 18;
	}

	@Override
	public void draw(GuiGraphicsExtractor graphics, int xOffset, int yOffset) {
		Matrix3x2fStack matrixStack = graphics.pose();
		if (primaryStack == null) {
			primaryStack = primarySupplier.get();
			secondaryStack = secondarySupplier.get();
		}

		// PORT(26.1): GUI items are render states with their own pipeline state; no GL depth toggle.
		matrixStack.pushMatrix();
		matrixStack.translate(xOffset, yOffset);

		matrixStack.pushMatrix();
		matrixStack.translate(1, 1);
		GuiGameElement.of(primaryStack)
			.submit(graphics);
		matrixStack.popMatrix();

		matrixStack.pushMatrix();
		matrixStack.translate(10, 10);
		matrixStack.scale(.5f, .5f);
		GuiGameElement.of(secondaryStack)
			.submit(graphics);
		matrixStack.popMatrix();

		matrixStack.popMatrix();
	}

}
