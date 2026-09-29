package com.simibubi.create.content.contraptions.chassis;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.Nudge;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public class StickerRenderer extends SafeBlockEntityRenderer<StickerBlockEntity, StickerRenderer.StickerRenderState> {

	public StickerRenderer(BlockEntityRendererProvider.Context context) {
	}

	/**
	 * Everything the sticker head needs to be drawn, read while the block entity was still in reach.
	 *
	 * {@code nudgeSeed} is the block entity's identity hash. It is copied rather than recomputed because
	 * {@code nudge} uses it to give each sticker a stable sub-pixel offset; deriving it from anything
	 * else during submission would make identical stickers stop looking different.
	 */
	public static class StickerRenderState extends CreateBlockEntityRenderState {
		public boolean visualized;
		public float offset;
		public Direction facing = Direction.UP;
		public int nudgeSeed;
	}

	@Override
	public StickerRenderState createRenderState() {
		return new StickerRenderState();
	}

	@Override
	protected void extractSafe(StickerBlockEntity be, StickerRenderState state, float partialTicks,
		Vec3 cameraPosition) {
		state.visualized = VisualizationManager.supportsVisualization(be.getLevel());
		if (state.visualized)
			return;

		state.virtual = be.isVirtual();
		state.nudgeSeed = be.hashCode();
		state.facing = state.blockState.getValue(StickerBlock.FACING);

		float offset = be.piston.getValue(AnimationTickHolder.getPartialTicks());
		// A sticker in a level that is not the one being played is not animating; it shows its end state.
		if (be.getLevel() != Minecraft.getInstance().level && !be.isVirtual())
			offset = state.blockState.getValue(StickerBlock.EXTENDED) ? 1 : 0;
		state.offset = offset;
	}

	@Override
	protected void submitSafe(StickerRenderState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {
		if (state.visualized)
			return;

		// Catnip 26.1's SuperByteBuffer no longer extends Flywheel's Transform, so center/rotate/uncenter
		// are gone from the buffer. The transform belongs on the pose now - which is also where the
		// reference port puts it - and the buffer is rendered into whatever pose it is handed.
		Nudge.apply(ms, state.nudgeSeed);
		ms.translate(0.5, 0.5, 0.5);
		ms.mulPose(Axis.YP.rotationDegrees(AngleHelper.horizontalAngle(state.facing)));
		ms.mulPose(Axis.XP.rotationDegrees(AngleHelper.verticalAngle(state.facing) + 90));
		ms.translate(-0.5, -0.5, -0.5);
		ms.translate(0, (state.offset * state.offset) * 4 / 16f, 0);

		SuperByteBuffer head = CachedBuffers.partial(AllPartialModels.STICKER_HEAD, state.blockState);
		head.light(state.lightCoords);

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), head);
	}
}
