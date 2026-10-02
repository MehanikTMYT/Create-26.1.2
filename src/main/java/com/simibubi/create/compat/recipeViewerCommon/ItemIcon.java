package com.simibubi.create.compat.recipeViewerCommon;

import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;
import org.joml.Matrix3x2fStack;

public class ItemIcon implements GuiDrawable {

	private Supplier<ItemStack> supplier;
	private ItemStack stack;

	public ItemIcon(Supplier<ItemStack> stack) {
		this.supplier = stack;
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
		if (stack == null) {
			stack = supplier.get();
		}

		// PORT(26.1): GUI items are render states with their own pipeline state; no GL depth toggle.
		matrixStack.pushMatrix();
		matrixStack.translate(xOffset + 1, yOffset + 1);

		GuiGameElement.of(stack)
			.submit(graphics);

		matrixStack.popMatrix();
	}


}
