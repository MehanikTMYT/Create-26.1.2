package com.simibubi.create.content.redstone.displayLink;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class LinkBulbRenderer extends SafeBlockEntityRenderer<LinkWithBulbBlockEntity, LinkBulbRenderer.State> {

	/** How brightly the bulb is glowing, and where on the block it sits. */
	public static class State extends CreateBlockEntityRenderState {
		public boolean draw;
		public int color;
		public Direction face = Direction.UP;
		public Vec3 bulbOffset = Vec3.ZERO;
	}

	public LinkBulbRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(LinkWithBulbBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.draw = false;

		float glow = be.getGlow(partialTicks);
		if (glow < .125f)
			return;

		glow = (float) (1 - (2 * Math.pow(glow - .75f, 2)));
		glow = Mth.clamp(glow, -1, 1);

		state.draw = true;
		state.color = (int) (200 * glow);
		state.face = be.getBulbFacing(be.getBlockState());
		state.bulbOffset = be.getBulbOffset(be.getBlockState());
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.draw)
			return;

		var msr = TransformStack.of(ms);
		Direction face = state.face;

		ms.pushPose();
		msr.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(face) + 180)
			.rotateXDegrees(-AngleHelper.verticalAngle(face) - 90)
			.uncenter();

		SuperBufferSubmit.submit(collector, ms, RenderTypes.translucentMovingBlock(),
			CachedBuffers.partial(AllPartialModels.DISPLAY_LINK_TUBE, state.blockState)
				.translate(state.bulbOffset)
				.light(LightCoordsUtil.FULL_BRIGHT));

		int color = state.color;
		SuperBufferSubmit.submit(collector, ms, com.simibubi.create.foundation.render.RenderTypes.additive(),
			CachedBuffers.partial(AllPartialModels.DISPLAY_LINK_GLOW, state.blockState)
				.translate(state.bulbOffset)
				.light(LightCoordsUtil.FULL_BRIGHT)
				.color(color, color, color, 255)
				.disableDiffuse());

		ms.popPose();
	}

}
