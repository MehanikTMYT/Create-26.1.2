package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;

/**
 * Adds the line width to every vertex written into a lines buffer.
 *
 * <p>PORT(26.1): {@code RenderTypes.lines()} vertices carry a LineWidth element, and the buffer builder rejects a
 * vertex without it ("Missing elements in vertex: LineWidth"). 1.21 took the width from the GL state, so Create's
 * outline drawers (track selection, chain conveyor, custom block outlines) write position, colour and normal only.
 * Wrapping their consumer gives each vertex the width vanilla's block outline uses.
 */
public final class LineWidthVertexConsumer implements VertexConsumer {

	private final VertexConsumer delegate;
	private final float width;

	private LineWidthVertexConsumer(VertexConsumer delegate, float width) {
		this.delegate = delegate;
		this.width = width;
	}

	/** The consumer for {@code RenderTypes.lines()}, with the window's outline width (as vanilla's block outline). */
	public static VertexConsumer of(VertexConsumer lines) {
		return new LineWidthVertexConsumer(lines, Minecraft.getInstance().gameRenderer.getGameRenderState().windowRenderState.appropriateLineWidth);
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		delegate.addVertex(x, y, z)
			.setLineWidth(width);
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		delegate.setColor(r, g, b, a);
		return this;
	}

	@Override
	public VertexConsumer setColor(int color) {
		delegate.setColor(color);
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		delegate.setUv(u, v);
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		delegate.setUv1(u, v);
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		delegate.setUv2(u, v);
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		delegate.setNormal(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float lineWidth) {
		delegate.setLineWidth(lineWidth);
		return this;
	}
}
