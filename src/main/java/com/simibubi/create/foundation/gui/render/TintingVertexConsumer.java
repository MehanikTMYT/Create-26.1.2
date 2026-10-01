package com.simibubi.create.foundation.gui.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.ARGB;

/** Multiplies every vertex colour by a fixed ARGB tint (GUI scene element colour). */
final class TintingVertexConsumer implements VertexConsumer {
	private final VertexConsumer delegate;
	private final int tint;

	TintingVertexConsumer(VertexConsumer delegate, int tint) {
		this.delegate = delegate;
		this.tint = tint;
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		delegate.addVertex(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		return setColor(ARGB.color(a, r, g, b));
	}

	@Override
	public VertexConsumer setColor(int color) {
		delegate.setColor(ARGB.multiply(color, tint));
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
	public VertexConsumer setLineWidth(float width) {
		delegate.setLineWidth(width);
		return this;
	}
}
