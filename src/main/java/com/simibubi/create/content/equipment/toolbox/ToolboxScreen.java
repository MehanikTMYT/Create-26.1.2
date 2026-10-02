package com.simibubi.create.content.equipment.toolbox;

import com.simibubi.create.foundation.gui.LegacyTextColor;
import com.simibubi.create.foundation.gui.render.GuiScene;
import java.util.Collections;
import java.util.List;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.api.platform.CatnipServices;
import com.simibubi.create.foundation.utility.CreateLang;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import com.simibubi.create.foundation.networking.CreateNetwork;

public class ToolboxScreen extends AbstractSimiContainerScreen<ToolboxMenu> {

	/** NeoForge's historical AbstractContainerScreen#getSlotColor default. */
	private static final int SLOT_HIGHLIGHT_COLOR = 0x80_FFFFFF;

	protected static final AllGuiTextures BG = AllGuiTextures.TOOLBOX;
	protected static final AllGuiTextures PLAYER = AllGuiTextures.PLAYER_INVENTORY;

	protected Slot hoveredToolboxSlot;
	private IconButton confirmButton;
	private IconButton disposeButton;
	private DyeColor color;

	private List<Rect2i> extraAreas = Collections.emptyList();

	public ToolboxScreen(ToolboxMenu menu, Inventory inv, Component title) {
		super(menu, inv, title, 30 + BG.getWidth(), BG.getHeight() + PLAYER.getHeight() - 24);
		init();
	}

	@Override
	protected void init() {
		setWindowOffset(-11, 0);
		super.init();
		clearWidgets();

		color = menu.contentHolder.getColor();

		confirmButton = new IconButton(leftPos + 30 + BG.getWidth() - 33, topPos + BG.getHeight() - 24, AllIcons.I_CONFIRM);
		confirmButton.withCallback(() -> {
			minecraft.player.closeContainer();
		});
		addRenderableWidget(confirmButton);

		disposeButton = new IconButton(leftPos + 30 + 81, topPos + 69, AllIcons.I_TOOLBOX);
		disposeButton.withCallback(() -> {
			CreateNetwork.sendToServer(new ToolboxDisposeAllPacket(menu.contentHolder.getBlockPos()));
		});
		disposeButton.setToolTip(CreateLang.translateDirect("toolbox.depositBox"));
		addRenderableWidget(disposeButton);

		extraAreas = ImmutableList.of(
			new Rect2i(leftPos + 30 + BG.getWidth(), topPos + BG.getHeight() - 15 - 34 - 6, 72, 68)
		);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		menu.renderPass = true;
		super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
		menu.renderPass = false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		super.extractBackground(graphics, mouseX, mouseY, partialTicks);
		int x = leftPos + imageWidth - BG.getWidth();
		int y = topPos;

		BG.render(graphics, x, y);
		graphics.text(font, title, x + 15, y + 4, LegacyTextColor.adjust(0x592424), false);

		int invX = leftPos;
		int invY = topPos + imageHeight - PLAYER.getHeight();
		renderPlayerInventory(graphics, invX, invY);

		renderToolbox(graphics, x + BG.getWidth() + 50, y + BG.getHeight() + 12, partialTicks);

		Matrix3x2fStack ms = graphics.pose();

		hoveredToolboxSlot = null;
		for (int compartment = 0; compartment < 8; compartment++) {
			int baseIndex = compartment * ToolboxInventory.STACKS_PER_COMPARTMENT;
			Slot slot = menu.slots.get(baseIndex);
			ItemStack itemstack = slot.getItem();
			int i = slot.x + leftPos;
			int j = slot.y + topPos;

			if (itemstack.isEmpty())
				itemstack = menu.getFilter(compartment);

			if (!itemstack.isEmpty()) {
				int count = menu.totalCountInCompartment(compartment);
				String s = String.valueOf(count);
				// The depth-test toggles are gone with the immediate pipeline; GUI ordering is by
				// stratum and submission order now, and the item is already drawn after the slot.
				graphics.item(minecraft.player, itemstack, i, j, 0);
				graphics.itemDecorations(font, itemstack, i, j, s);
			}

			if (isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
				hoveredToolboxSlot = slot;
				// NeoForge's getSlotColor hook is gone in 26.1 - vanilla highlights slots with the
				// container/slot_highlight_* sprites, which are private to AbstractContainerScreen.
				// This keeps the highlight the hook's own default colour, drawn as a plain fill;
				// the colour mask that used to keep the alpha channel untouched has no counterpart
				// and no visible effect on the GUI pipeline.
				graphics.fillGradient(i, j, i + 16, j + 16, SLOT_HIGHLIGHT_COLOR, SLOT_HIGHLIGHT_COLOR);
			}
		}
	}

	// PORT(26.1): 3D in the 2D GUI goes through GuiScene; the transforms are 1.21's, including the drawer slide
	// (z) that a 2D pose cannot hold.
	private void renderToolbox(GuiGraphicsExtractor graphics, int x, int y, float partialTicks) {
		GuiScene scene = GuiScene.of(graphics);
		PoseStack ms = scene.pose();
		TransformStack.of(ms)
			.pushPose()
			.translate(x, y, 100)
			.scale(50)
			.rotateXDegrees(-22)
			.rotateYDegrees(-202);

		scene.block(AllBlocks.TOOLBOXES.get(color)
			.getDefaultState())
			.add();

		TransformStack.of(ms)
			.pushPose()
			.translate(0, -6 / 16f, 12 / 16f)
			.rotateXDegrees(-105 * menu.contentHolder.lid.getValue(partialTicks))
			.translate(0, 6 / 16f, -12 / 16f);
		scene.partial(AllPartialModels.TOOLBOX_LIDS.get(color))
			.add();
		ms.popPose();

		for (int offset : Iterate.zeroAndOne) {
			ms.pushPose();
			ms.translate(0, -offset * 1 / 8f,
				menu.contentHolder.drawers.getValue(partialTicks) * -.175f * (2 - offset));
			scene.partial(AllPartialModels.TOOLBOX_DRAWER)
				.add();
			ms.popPose();
		}
		ms.popPose();
		scene.submit();
	}

	@Override
	protected void renderForeground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		if (hoveredToolboxSlot != null)
			hoveredSlot = hoveredToolboxSlot;
		super.renderForeground(graphics, mouseX, mouseY, partialTicks);
	}

	@Override
	public List<Rect2i> getExtraAreas() {
		return extraAreas;
	}

}
