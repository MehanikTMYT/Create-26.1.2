package com.simibubi.create.foundation.render;

import java.util.function.BiConsumer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/**
 * Replaces the vanilla block outline with Create's own lines.
 *
 * <p>PORT(26.1): {@code RenderHighlightEvent.Block} is gone. Outlines are extracted
 * ({@link ExtractBlockOutlineRenderStateEvent}) and drawn later by a {@code CustomBlockOutlineRenderer}, which
 * is called once for the opaque and once for the translucent pass. Everything the drawer needs must therefore be
 * resolved before calling this; the drawer runs in block-local space, once, in the pass vanilla would have used,
 * and the vanilla outline is suppressed in both.
 */
public final class BlockOutlines {

	private BlockOutlines() {
	}

	public static void replace(ExtractBlockOutlineRenderStateEvent event, BiConsumer<PoseStack, VertexConsumer> drawer) {
		BlockPos pos = event.getBlockPos();
		event.addCustomRenderer((state, buffer, ms, translucentPass, levelState) -> {
			if (state.isTranslucent() != translucentPass)
				return true;
			Vec3 camera = levelState.cameraRenderState.pos;
			ms.pushPose();
			ms.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
			drawer.accept(ms, LineWidthVertexConsumer.of(buffer.getBuffer(RenderTypes.lines())));
			ms.popPose();
			buffer.endLastBatch();
			return true;
		});
	}
}
