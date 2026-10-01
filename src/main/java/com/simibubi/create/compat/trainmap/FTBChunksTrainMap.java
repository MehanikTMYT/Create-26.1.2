package com.simibubi.create.compat.trainmap;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.RemovedGuiUtils;
import com.simibubi.create.foundation.utility.CreateLang;
import com.simibubi.create.infrastructure.config.AllConfigs;

import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.RegionMapPanel;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.ScreenWrapper;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.Mth;

import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Matrix3x2fStack;

public class FTBChunksTrainMap {

	private static int cancelTooltips = 0;
	private static boolean renderingTooltip = false;
	private static boolean requesting;

	public static void tick() {
		if (cancelTooltips > 0)
			cancelTooltips--;

		LargeMapScreen mapScreen = getAsLargeMapScreen(Minecraft.getInstance().screen);

		if (!AllConfigs.client().showTrainMapOverlay.get() || mapScreen == null) {
			if (requesting)
				TrainMapSyncClient.stopRequesting();
			requesting = false;
			return;
		}

		TrainMapManager.tick(mapScreen.currentDimension());
		requesting = true;
		TrainMapSyncClient.requestData();
	}

	public static void cancelTooltips(RenderTooltipEvent.Pre event) {
		if (getAsLargeMapScreen(Minecraft.getInstance().screen) == null)
			return;
		if (renderingTooltip || cancelTooltips == 0)
			return;
		event.setCanceled(true);
	}

	public static void mouseClick(InputEvent.MouseButton.Pre event) {
		LargeMapScreen screen = getAsLargeMapScreen(Minecraft.getInstance().screen);
		if (screen == null)
			return;
		if (TrainMapManager.handleToggleWidgetClick(screen.getMouseX(), screen.getMouseY(), 20, 2))
			event.setCanceled(true);
	}

	public static void renderGui(ScreenEvent.Render.Post event) {
		LargeMapScreen largeMapScreen = getAsLargeMapScreen(event.getScreen());
		if (largeMapScreen == null)
			return;
		Object panel = ObfuscationReflectionHelper.getPrivateValue(LargeMapScreen.class, largeMapScreen, "regionPanel");
		if (!(panel instanceof RegionMapPanel regionMapPanel))
			return;
		GuiGraphicsExtractor graphics = event.getGuiGraphics();
		if (!AllConfigs.client().showTrainMapOverlay.get()) {
			renderToggleWidgetAndTooltip(event, largeMapScreen, graphics);
			return;
		}

		int blocksPerRegion = 16 * 32;
		int minX = Mth.floor(regionMapPanel.getScrollX());
		int minY = Mth.floor(regionMapPanel.getScrollY());
		float regionTileSize = largeMapScreen.getRegionTileSize() / (float) blocksPerRegion;
		int regionMinX =
			ObfuscationReflectionHelper.getPrivateValue(RegionMapPanel.class, regionMapPanel, "regionMinX");
		int regionMinZ =
			ObfuscationReflectionHelper.getPrivateValue(RegionMapPanel.class, regionMapPanel, "regionMinZ");
		float mouseX = event.getMouseX();
		float mouseY = event.getMouseY();

		boolean linearFiltering = largeMapScreen.getRegionTileSize() * Minecraft.getInstance()
			.getWindow()
			.getGuiScale() < 512D;

		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();

		pose.translate(-minX, -minY);
		pose.scale(regionTileSize, regionTileSize);
		pose.translate(-regionMinX * blocksPerRegion, -regionMinZ * blocksPerRegion);

		mouseX += minX;
		mouseY += minY;
		mouseX /= regionTileSize;
		mouseY /= regionTileSize;
		mouseX += regionMinX * blocksPerRegion;
		mouseY += regionMinZ * blocksPerRegion;

		Rect2i bounds = new Rect2i(Mth.floor(minX / regionTileSize + regionMinX * blocksPerRegion),
			Mth.floor(minY / regionTileSize + regionMinZ * blocksPerRegion),
			Mth.floor(largeMapScreen.width / regionTileSize), Mth.floor(largeMapScreen.height / regionTileSize));

		List<FormattedText> tooltip = TrainMapManager.renderAndPick(graphics, Mth.floor(mouseX), Mth.floor(mouseY),
			linearFiltering, bounds);

		pose.popMatrix();

		if (!renderToggleWidgetAndTooltip(event, largeMapScreen, graphics) && tooltip != null) {
			renderingTooltip = true;
			RemovedGuiUtils.drawHoveringText(graphics, tooltip, event.getMouseX(), event.getMouseY(),
				largeMapScreen.width, largeMapScreen.height, 256, Minecraft.getInstance().font);
			renderingTooltip = false;
			cancelTooltips = 5;
		}

		pose.pushMatrix();
		pose.translate(0, 0);
		for (Widget widget : largeMapScreen.getWidgets()) {
			if (!widget.isEnabled())
				continue;
			if (widget == panel)
				continue;
			widget.draw(graphics, largeMapScreen.getTheme(), widget.getPosX(), widget.getPosY(), widget.getWidth(),
				widget.getHeight());
		}
		pose.popMatrix();
	}

	private static boolean renderToggleWidgetAndTooltip(ScreenEvent.Render.Post event, LargeMapScreen largeMapScreen,
		GuiGraphicsExtractor graphics) {
		TrainMapManager.renderToggleWidget(graphics, 20, 2);
		if (!TrainMapManager.isToggleWidgetHovered(event.getMouseX(), event.getMouseY(), 20, 2))
			return false;

		renderingTooltip = true;
		RemovedGuiUtils.drawHoveringText(graphics, List.of(CreateLang.translate("train_map.toggle")
			.component()), event.getMouseX(), event.getMouseY() + 20, largeMapScreen.width, largeMapScreen.height, 256,
			Minecraft.getInstance().font);
		renderingTooltip = false;
		cancelTooltips = 5;
		return true;
	}

	private static LargeMapScreen getAsLargeMapScreen(Screen screen) {
		if (!(screen instanceof ScreenWrapper screenWrapper))
			return null;
		BaseScreen wrapped = screenWrapper.getGui();
		if (!(wrapped instanceof LargeMapScreen largeMapScreen))
			return null;
		return largeMapScreen;
	}

}
