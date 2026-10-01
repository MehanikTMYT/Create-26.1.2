package com.simibubi.create.foundation.gui.render;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.gui.ILightingSettings;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Extracted {@link GuiScene}: every element with its final scene transform, ready to draw. Bounds are in GUI pixels
 * relative to {@link #pose()}; {@link #zCenter()} recentres the scene's depth inside the picture-in-picture
 * projection.
 */
public record GuiSceneRenderState(List<Element> elements, ILightingSettings lighting, float zCenter, Matrix3x2f pose,
	int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea) implements PictureInPictureRenderState {

	@Override
	public float scale() {
		return 1;
	}

	@Override
	public @Nullable ScreenRectangle bounds() {
		return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea);
	}

	/**
	 * One drawable: a block state (with optional block entity) or partial model drawn in the unit cube, or an item in
	 * the GUI item convention. {@code boundsSize}/{@code boundsOffset} describe the local cube used for pixel bounds.
	 */
	public record Element(Matrix4f pose, @Nullable BlockState state, @Nullable PartialModel partial,
		@Nullable ItemStackRenderState item, @Nullable BlockEntityRenderState blockEntity,
		@Nullable GuiScene.Drawer drawer, int color, float boundsSize, float boundsOffset) {
	}
}
