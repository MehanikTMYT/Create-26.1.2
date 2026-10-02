package com.simibubi.create.foundation.gui.menu;

import com.simibubi.create.foundation.gui.LegacyTextColor;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.foundation.gui.AllGuiTextures;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
@ParametersAreNonnullByDefault
public abstract class AbstractSimiContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

	protected int windowXOffset, windowYOffset;

	/**
	 * Uses vanilla's default window size of 176x166.
	 */
	public AbstractSimiContainerScreen(T container, Inventory inv, Component title) {
		super(container, inv, title);
	}

	/**
	 * 26.1 made {@code imageWidth}/{@code imageHeight} final and moved them into the constructor,
	 * which is where a window size is declared now - the old {@code setWindowSize} had to be called
	 * before {@code super.init()} precisely because it was writing those two fields early. The
	 * offset stays a setter: it is Create's own, it is applied in {@link #init()}, and screens that
	 * use it change it after construction.
	 */
	public AbstractSimiContainerScreen(T container, Inventory inv, Component title, int windowWidth, int windowHeight) {
		super(container, inv, title, windowWidth, windowHeight);
	}

	/**
	 * This method must be called before {@code super.init()}!
	 */
	protected void setWindowOffset(int xOffset, int yOffset) {
		windowXOffset = xOffset;
		windowYOffset = yOffset;
	}

	@Override
	protected void init() {
		super.init();
		leftPos += windowXOffset;
		topPos += windowYOffset;
	}

	// No containerTick override: since 26.1 Catnip ticks every screen's TickableGuiEventListener
	// children from a Minecraft#tick mixin ("supported automatically on all screens"), so walking
	// children() here as well would tick each widget twice per game tick.

	@SuppressWarnings("unchecked")
	protected <W extends GuiEventListener & Renderable & NarratableEntry> void addRenderableWidgets(W... widgets) {
		for (W widget : widgets) {
			addRenderableWidget(widget);
		}
	}

	protected <W extends GuiEventListener & Renderable & NarratableEntry> void addRenderableWidgets(Collection<W> widgets) {
		for (W widget : widgets) {
			addRenderableWidget(widget);
		}
	}

	protected void removeWidgets(GuiEventListener... widgets) {
		for (GuiEventListener widget : widgets) {
			removeWidget(widget);
		}
	}

	protected void removeWidgets(Collection<? extends GuiEventListener> widgets) {
		for (GuiEventListener widget : widgets) {
			removeWidget(widget);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		// Screens are handed a frame delta rather than an accumulated tick fraction; see the
		// javadoc on getGuiPartialTicks.
		partialTicks = AnimationTickHolder.getGuiPartialTicks();

		super.extractRenderState(graphics, mouseX, mouseY, partialTicks);

		renderForeground(graphics, mouseX, mouseY, partialTicks);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		// no-op to prevent screen- and inventory-title from being rendered at incorrect
		// location
		// could also set this.titleX/Y and this.playerInventoryTitleX/Y to the proper
		// values instead
	}

	/**
	 * Drawn on top of the window, its widgets and the carried item.
	 *
	 * <p>The slot tooltip is no longer requested here: 26.1's
	 * {@code AbstractContainerScreen#extractRenderState} already calls {@code extractTooltip}, and
	 * {@code AbstractSimiWidget} submits its own tooltip during extraction, gated on the widget's
	 * hover state rather than on a raw {@code isMouseOver} test. That is a real - and deliberate -
	 * behaviour change in one case: a widget whose tooltip region is clipped away by an enclosing
	 * scissor no longer shows a tooltip, because 26.1 computes {@code isHovered} as
	 * {@code containsPointInScissor(..) && areCoordinatesInRectangle(..)}. Create's scrolling lists
	 * are the screens that notice.
	 */
	protected void renderForeground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
	}

	public int getLeftOfCentered(int textureWidth) {
		return leftPos - windowXOffset + (imageWidth - textureWidth) / 2;
	}

	public void renderPlayerInventory(GuiGraphicsExtractor graphics, int x, int y) {
		AllGuiTextures.PLAYER_INVENTORY.render(graphics, x, y);
		graphics.text(font, playerInventoryTitle, x + 8, y + 6, LegacyTextColor.adjust(0x404040), false);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (getFocused() instanceof EditBox && !event.isEscape())
			return getFocused().keyPressed(event);
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (getFocused() != null && !getFocused().isMouseOver(event.x(), event.y()))
			setFocused(null);
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public GuiEventListener getFocused() {
		GuiEventListener focused = super.getFocused();
		if (focused instanceof AbstractWidget && !((AbstractWidget) focused).isFocused())
			focused = null;
		setFocused(focused);
		return focused;
	}

	/**
	 * Used for moving JEI out of the way of extra things like block renders.
	 *
	 * @return the space that the GUI takes up outside the normal rectangle defined
	 *         by {@link ContainerScreen}.
	 */
	public List<Rect2i> getExtraAreas() {
		return Collections.emptyList();
	}

	@Deprecated
	protected void debugWindowArea(GuiGraphicsExtractor graphics) {
		graphics.fill(leftPos + imageWidth, topPos + imageHeight, leftPos, topPos, 0xD3D3D3D3);
	}

	@Deprecated
	protected void debugExtraAreas(GuiGraphicsExtractor graphics) {
		for (Rect2i area : getExtraAreas()) {
			graphics.fill(area.getX() + area.getWidth(), area.getY() + area.getHeight(), area.getX(), area.getY(),
				0xD3D3D3D3);
		}
	}

	protected void playUiSound(SoundEvent sound, float volume, float pitch) {
		net.minecraft.client.Minecraft.getInstance()
			.getSoundManager()
			.play(SimpleSoundInstance.forUI(sound, pitch, volume * 0.25f));
	}

}
