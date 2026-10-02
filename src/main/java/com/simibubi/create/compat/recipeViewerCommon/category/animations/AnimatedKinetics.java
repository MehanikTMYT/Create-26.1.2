package com.simibubi.create.compat.recipeViewerCommon.category.animations;

import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.simibubi.create.foundation.gui.render.GuiScene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.gui.CustomLightingSettings;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.gui.ILightingSettings;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public abstract class AnimatedKinetics implements GuiDrawable {

	public int offset = 0;

	public static final ILightingSettings DEFAULT_LIGHTING = CustomLightingSettings.builder()
			.firstLightRotation(12.5f, -45.0f)
			.secondLightRotation(-20.0f, -50.0f)
			.build();

	/**
	 * A 3D scene for one animation frame, lit like the 1.21 animations.
	 *
	 * <p>PORT(26.1): GUI drawing is 2D now and Catnip's elements cannot rotate, so each animation builds a
	 * {@link GuiScene} (one depth-tested picture-in-picture for all of its parts) instead of drawing elements one
	 * by one on the GUI pose.
	 */
	public static GuiScene scene(GuiGraphicsExtractor graphics) {
		return GuiScene.of(graphics)
			.lighting(DEFAULT_LIGHTING);
	}

	/**
	 * <b>Only use this method outside of subclasses.</b>
	 * Use {@link #blockElement(GuiScene, BlockState)} if calling from inside a subclass.
	 */
	public static GuiScene.Element defaultBlockElement(GuiScene scene, BlockState state) {
		return scene.block(state);
	}

	/**
	 * <b>Only use this method outside of subclasses.</b>
	 * Use {@link #blockElement(GuiScene, PartialModel)} if calling from inside a subclass.
	 */
	public static GuiScene.Element defaultBlockElement(GuiScene scene, PartialModel partial) {
		return scene.partial(partial);
	}

	public static float getCurrentAngle() {
		return (AnimationTickHolder.getRenderTime() * 4f) % 360;
	}

	protected BlockState shaft(Axis axis) {
		return AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, axis);
	}

	protected PartialModel cogwheel() {
		return AllPartialModels.SHAFTLESS_COGWHEEL;
	}

	protected GuiScene.Element blockElement(GuiScene scene, BlockState state) {
		return defaultBlockElement(scene, state);
	}

	protected GuiScene.Element blockElement(GuiScene scene, PartialModel partial) {
		return defaultBlockElement(scene, partial);
	}

	@Override
	public int getWidth() {
		return 50;
	}

	@Override
	public int getHeight() {
		return 50;
	}

}
