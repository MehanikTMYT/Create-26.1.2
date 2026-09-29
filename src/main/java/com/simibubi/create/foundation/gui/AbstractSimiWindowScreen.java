package com.simibubi.create.foundation.gui;

import java.util.Collection;

import javax.annotation.ParametersAreNonnullByDefault;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.gui.AbstractSimiScreen;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Create's windowed screen base: a menu-less screen that draws one centered window of a fixed
 * size, the way {@link com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen} does
 * for menu-backed screens.
 *
 * <p>Until 26.1 this layout lived in Catnip's {@link AbstractSimiScreen}. Catnip dropped it on its
 * own 26.1 line - the class is fully ported there and deliberately carries only
 * {@code isPauseScreen}, {@code shouldCloseOnE} and {@code getRenderables} - so the abstraction is
 * owned here now. Nothing outside Create consumed it: Catnip's remaining windowed screens
 * ({@code ConfirmationScreen} and {@code api.client.config}) are the ones still awaiting their own
 * port and are excluded from Catnip's build, and Ponder never used it.
 *
 * <p>The geometry is the historical one, unchanged: the window is centred in the screen and then
 * displaced by the offset, so {@code guiLeft == (width - windowWidth) / 2 + windowXOffset}. That is
 * the same formula {@code AbstractSimiContainerScreen} applies to vanilla's {@code leftPos}, which
 * is why {@code guiLeft}/{@code guiTop} stay plain protected fields here rather than becoming
 * accessors - 26.1's own {@code AbstractContainerScreen} still exposes {@code leftPos}/{@code
 * topPos} that way, and screens read them in {@code init} as much as during extraction.
 */
@OnlyIn(Dist.CLIENT)
@ParametersAreNonnullByDefault
public abstract class AbstractSimiWindowScreen extends AbstractSimiScreen {

	/**
	 * The dim behind a screen that covers the world. Historical value, carried over verbatim;
	 * screens fade it in themselves via {@link #extractBackground}.
	 */
	protected static final Color BACKGROUND_COLOR = new Color(0x50_101010, true).setImmutable();

	protected int windowWidth, windowHeight;
	protected int windowXOffset, windowYOffset;
	protected int guiLeft, guiTop;

	protected AbstractSimiWindowScreen(Component title) {
		super(title);
	}

	protected AbstractSimiWindowScreen() {
		this(CommonComponents.EMPTY);
	}

	/**
	 * This method must be called before {@code super.init()}!
	 */
	protected void setWindowSize(int width, int height) {
		windowWidth = width;
		windowHeight = height;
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
		guiLeft = WindowLayout.origin(width, windowWidth, windowXOffset);
		guiTop = WindowLayout.origin(height, windowHeight, windowYOffset);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
		// Screens are handed a frame delta rather than an accumulated tick fraction; see the
		// javadoc on getGuiPartialTicks. Every window animation below expects the latter.
		partialTicks = AnimationTickHolder.getGuiPartialTicks();

		renderWindow(graphics, mouseX, mouseY, partialTicks);
		// Screen#extractRenderState walks this.renderables, so widgets land between the window
		// body and the foreground, exactly where they were drawn before.
		super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
		renderWindowForeground(graphics, mouseX, mouseY, partialTicks);
	}

	/**
	 * Draw the window itself. Runs before the widgets.
	 */
	protected void renderWindow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {}

	/**
	 * Draw on top of the window and its widgets.
	 */
	protected void renderWindowForeground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {}

	@SuppressWarnings("unchecked")
	protected <W extends GuiEventListener & Renderable & NarratableEntry> void addRenderableWidgets(W... widgets) {
		for (W widget : widgets)
			addRenderableWidget(widget);
	}

	protected <W extends GuiEventListener & Renderable & NarratableEntry> void addRenderableWidgets(Collection<W> widgets) {
		for (W widget : widgets)
			addRenderableWidget(widget);
	}

	protected void removeWidgets(GuiEventListener... widgets) {
		for (GuiEventListener widget : widgets)
			removeWidget(widget);
	}

	protected void removeWidgets(Collection<? extends GuiEventListener> widgets) {
		for (GuiEventListener widget : widgets)
			removeWidget(widget);
	}

}
