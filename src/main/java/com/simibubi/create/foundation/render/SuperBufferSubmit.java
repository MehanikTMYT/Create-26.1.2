package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Hands a {@link SuperByteBuffer} to 26.1.2's submission pipeline.
 *
 * Create's geometry lives in Catnip's SuperByteBuffer, which writes into a {@code VertexConsumer}. In
 * 26.1.2 a block-entity renderer no longer holds a buffer source to get one from; it submits work and
 * the pipeline calls back with a consumer later. {@code submitCustomGeometry} is that callback, and
 * this is the one place Create adapts between the two.
 *
 * The adaptation is not cosmetic. The callback is handed a {@link PoseStack.Pose} - a snapshot - rather
 * than the live {@link PoseStack}, precisely because it may run after the caller's stack has been
 * popped. Capturing the caller's stack in the lambda would compile and would draw with whatever
 * transform happened to be on top at callback time. So the snapshot is copied into a fresh stack here,
 * which is exact: {@code renderInto} reads only {@code last()}.
 */
public final class SuperBufferSubmit {

	private SuperBufferSubmit() {
	}

	/**
	 * Submits one buffer for drawing under the given render type.
	 *
	 * @param collector  the frame's collector, from {@code submit}
	 * @param ms         the transform to draw at; read now, not retained
	 * @param renderType which pass to draw in - see the Round 49 mapping of the removed named layers
	 * @param buffer     the geometry; must not be mutated after this call returns
	 */
	public static void submit(SubmitNodeCollector collector, PoseStack ms, RenderType renderType,
		SuperByteBuffer buffer) {
		collector.submitCustomGeometry(ms, renderType, (pose, vertexConsumer) -> {
			PoseStack snapshot = new PoseStack();
			snapshot.last()
				.set(pose);
			// Catnip writes block-format vertices; entity-format types also need overlay and normal.
			BlockToEntityVertexConsumer.write(renderType.format(), vertexConsumer, pose.pose(),
				consumer -> buffer.renderInto(snapshot, consumer));
		});
	}
}
