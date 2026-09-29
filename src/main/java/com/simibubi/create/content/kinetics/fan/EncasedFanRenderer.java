package com.simibubi.create.content.kinetics.fan;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class EncasedFanRenderer extends KineticBlockEntityRenderer<EncasedFanBlockEntity, EncasedFanRenderer.State> {

	/**
	 * A fan lights its two halves from the blocks on either side of it, so it carries two light values
	 * rather than using the one the dispatcher sampled at its own position.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public Direction direction = Direction.UP;
		public int lightBehind;
		public int lightInFront;
		public float fanAngle;
	}

	public EncasedFanRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(EncasedFanBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		if (state.visualized)
			return;

		Direction direction = be.getBlockState()
			.getValue(FACING);
		state.direction = direction;
		state.lightBehind =
			LevelRenderer.getLightCoords(be.getLevel(), be.getBlockPos().relative(direction.getOpposite()));
		state.lightInFront = LevelRenderer.getLightCoords(be.getLevel(), be.getBlockPos().relative(direction));

		float time = AnimationTime.getRenderTime(be.getLevel());
		float speed = be.getSpeed() * 5;
		if (speed > 0)
			speed = Mth.clamp(speed, 80, 64 * 20);
		if (speed < 0)
			speed = Mth.clamp(speed, -64 * 20, -80);
		float angle = (time * speed * 3 / 10f) % 360;
		state.fanAngle = angle / 180f * (float) Math.PI;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		SuperByteBuffer shaftHalf = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state.blockState,
			state.direction.getOpposite());
		SuperByteBuffer fanInner = CachedBuffers.partialFacing(AllPartialModels.ENCASED_FAN_INNER, state.blockState,
			state.direction.getOpposite());

		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
			kineticRotationTransform(shaftHalf, state, state.lightBehind));
		SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), kineticRotationTransform(fanInner,
			state.direction.getAxis(), state.fanAngle, state.color, state.lightInFront));
	}

}
