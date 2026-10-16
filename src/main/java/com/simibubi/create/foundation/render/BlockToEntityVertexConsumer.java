package com.simibubi.create.foundation.render;

import org.joml.Matrix4fc;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Lets a block-format vertex stream feed an entity-format buffer.
 *
 * <p>PORT(26.1): Catnip's {@code SuperByteBuffer#renderInto} writes the 26.1 {@code BLOCK} vertex (position, colour,
 * UV0, light). Several of Create's passes draw those buffers with entity-format render types (item partial models,
 * {@code Sheets.cutoutBlockSheet()}, the glowing item types built on {@code ENTITY_SNIPPET}), whose vertices also need
 * UV1 (overlay) and a normal - the buffer builder rejects the vertex otherwise ("Missing elements in vertex: UV1,
 * Normal"). 1.21's renderInto wrote both. This adapter collects each quad, then emits it with no overlay and the quad's
 * geometric normal, which is what 1.21 wrote for the flat quads of a baked model. The positions arrive already
 * transformed, so the normal is computed in the same space; a mirroring pose (negative determinant, e.g. the GUI's
 * y flip) reverses the winding, so the normal is flipped back.
 */
public final class BlockToEntityVertexConsumer implements VertexConsumer {

	private final VertexConsumer delegate;
	private final float normalSign;

	private final float[] x = new float[4], y = new float[4], z = new float[4], u = new float[4], v = new float[4];
	private final int[] color = new int[4], light = new int[4];
	private int count = -1;
	private final Vector3f a = new Vector3f(), b = new Vector3f();

	private BlockToEntityVertexConsumer(VertexConsumer delegate, Matrix4fc pose) {
		this.delegate = delegate;
		this.normalSign = pose.determinant() < 0 ? -1 : 1;
	}

	/** Whether vertices for this format need the overlay / normal a block-format writer leaves out. */
	public static boolean needsAdapting(VertexFormat format) {
		return format.contains(VertexFormatElement.NORMAL) || format.contains(VertexFormatElement.UV1);
	}

	/** Runs {@code writer} against {@code target}, adapting block-format vertices when the format needs it. */
	public static void write(VertexFormat format, VertexConsumer target, Matrix4fc pose,
		java.util.function.Consumer<VertexConsumer> writer) {
		if (!needsAdapting(format)) {
			writer.accept(target);
			return;
		}
		BlockToEntityVertexConsumer adapter = new BlockToEntityVertexConsumer(target, pose);
		writer.accept(adapter);
		adapter.flush();
	}

	@Override
	public VertexConsumer addVertex(float px, float py, float pz) {
		if (count == 3)
			flush();
		count++;
		x[count] = px;
		y[count] = py;
		z[count] = pz;
		color[count] = 0xFFFFFFFF;
		u[count] = 0;
		v[count] = 0;
		light[count] = 0;
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int bl, int al) {
		color[count] = (al & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | bl & 0xFF;
		return this;
	}

	@Override
	public VertexConsumer setColor(int argb) {
		color[count] = argb;
		return this;
	}

	@Override
	public VertexConsumer setUv(float pu, float pv) {
		u[count] = pu;
		v[count] = pv;
		return this;
	}

	@Override
	public VertexConsumer setUv1(int pu, int pv) {
		return this;
	}

	@Override
	public VertexConsumer setUv2(int pu, int pv) {
		light[count] = pu & 0xFFFF | (pv & 0xFFFF) << 16;
		return this;
	}

	@Override
	public VertexConsumer setNormal(float nx, float ny, float nz) {
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float width) {
		return this;
	}

	/** Emits the collected vertices (a full quad, or a trailing partial one with an upward normal). */
	private void flush() {
		if (count < 0)
			return;
		float nx = 0, ny = 1, nz = 0;
		if (count == 3) {
			a.set(x[2] - x[0], y[2] - y[0], z[2] - z[0]);
			b.set(x[3] - x[1], y[3] - y[1], z[3] - z[1]);
			a.cross(b);
			if (a.lengthSquared() > 1e-12f) {
				a.normalize(normalSign);
				nx = a.x;
				ny = a.y;
				nz = a.z;
			}
		}
		for (int i = 0; i <= count; i++)
			delegate.addVertex(x[i], y[i], z[i], color[i], u[i], v[i], OverlayTexture.NO_OVERLAY, light[i], nx, ny, nz);
		count = -1;
	}
}
