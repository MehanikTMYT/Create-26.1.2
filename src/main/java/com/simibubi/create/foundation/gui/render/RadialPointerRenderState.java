package com.simibubi.create.foundation.gui.render;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.createmod.catnip.api.client.render.CatnipRenderPipelines;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/**
 * The small fading wedge that points at the selected sector of a radial menu.
 *
 * <p>It used to be drawn by hand - a {@code TRIANGLE_FAN} built on a {@code Tesselator}, uploaded
 * through {@code BufferUploader} under {@code GameRenderer::getPositionColorShader}. 26.1 replaces
 * immediate GUI drawing with render states collected during extraction, so the shape moves into one:
 * the same seven vertices, the same colours, now submitted through Catnip's public
 * {@code TRIANGLE_FAN} pipeline rather than a shader picked at draw time. The caller's 2D pose is
 * captured here, which is why the state is immutable and safe to submit more than once per frame.
 *
 * @param pose the GUI transform at submission time
 * @param rgb  the wedge colour; the centre vertex is drawn at {@code centerAlpha}, the rim at
 *             {@code rimAlpha}
 */
public record RadialPointerRenderState(Matrix3x2f pose, float r, float g, float b, float centerAlpha,
									   float rimAlpha) implements GuiElementRenderState {

	/** Historical geometry: a 10x5 wedge centred on the origin, pointing up (-Y). */
	private static final float[][] RIM = { { 5, -5 }, { 3, -4.5f }, { 0, -4.2f }, { -3, -4.5f }, { -5, -5 } };

	@Override
	public RenderPipeline pipeline() {
		return CatnipRenderPipelines.TRIANGLE_FAN;
	}

	@Override
	public void buildVertices(VertexConsumer consumer) {
		consumer.addVertexWith2DPose(pose, 0, 0)
			.setColor(r, g, b, centerAlpha);
		for (float[] point : RIM)
			consumer.addVertexWith2DPose(pose, point[0], point[1])
				.setColor(r, g, b, rimAlpha);
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return null;
	}

	@Override
	public ScreenRectangle bounds() {
		return new ScreenRectangle(-5, -5, 10, 5).transformMaxBounds(pose);
	}

}
