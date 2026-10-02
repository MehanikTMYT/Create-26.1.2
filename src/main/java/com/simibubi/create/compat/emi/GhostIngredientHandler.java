package com.simibubi.create.compat.emi;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.content.logistics.filter.AttributeFilterScreen;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.gui.menu.GhostItemMenu;
import com.simibubi.create.foundation.gui.menu.GhostItemSubmitPacket;
import com.simibubi.create.foundation.networking.CreateNetwork;

import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Dropping an item from EMI onto a ghost (filter) slot sets it, as dragging from JEI did. While dragging, the slots that
 * accept the stack are highlighted.
 */
@ParametersAreNonnullByDefault
public class GhostIngredientHandler<T extends GhostItemMenu<?>> implements EmiDragDropHandler<AbstractSimiContainerScreen<T>> {

	private static final int INVENTORY_SIZE = 36;

	@Override
	public boolean dropStack(AbstractSimiContainerScreen<T> gui, EmiIngredient ingredient, int x, int y) {
		ItemStack stack = singleItem(ingredient);
		if (stack.isEmpty())
			return false;
		boolean isAttributeFilter = gui instanceof AttributeFilterScreen;
		for (int i = INVENTORY_SIZE; i < gui.getMenu().slots.size(); i++) {
			Slot slot = gui.getMenu().slots.get(i);
			if (slot.isActive() && area(gui, slot).contains(x, y)) {
				accept(gui, i - INVENTORY_SIZE, stack, isAttributeFilter);
				return true;
			}
			// Only accept items in 1st slot. 2nd is used for functionality, don't wanna
			// override that one
			if (isAttributeFilter)
				break;
		}
		return false;
	}

	@Override
	public void render(AbstractSimiContainerScreen<T> gui, EmiIngredient ingredient, GuiGraphicsExtractor graphics, int mouseX,
					   int mouseY, float delta) {
		if (singleItem(ingredient).isEmpty())
			return;
		boolean isAttributeFilter = gui instanceof AttributeFilterScreen;
		for (int i = INVENTORY_SIZE; i < gui.getMenu().slots.size(); i++) {
			Slot slot = gui.getMenu().slots.get(i);
			if (slot.isActive()) {
				Rect2i area = area(gui, slot);
				graphics.fill(area.getX(), area.getY(), area.getX() + area.getWidth(), area.getY() + area.getHeight(),
					0x8822BB33);
			}
			if (isAttributeFilter)
				break;
		}
	}

	private static ItemStack singleItem(EmiIngredient ingredient) {
		List<EmiStack> stacks = ingredient.getEmiStacks();
		if (stacks.size() != 1)
			return ItemStack.EMPTY;
		return stacks.getFirst()
			.getItemStack();
	}

	private static Rect2i area(AbstractSimiContainerScreen<?> gui, Slot slot) {
		return new Rect2i(gui.getGuiLeft() + slot.x, gui.getGuiTop() + slot.y, 16, 16);
	}

	private void accept(AbstractSimiContainerScreen<T> gui, int slotIndex, ItemStack stack, boolean isAttributeFilter) {
		stack = stack.copyWithCount(1);
		gui.getMenu().ghostInventory.setStackInSlot(slotIndex, stack);
		if (isAttributeFilter)
			return;
		// sync new filter contents with server
		CreateNetwork.sendToServer(new GhostItemSubmitPacket(stack, slotIndex));
	}
}
