package com.simibubi.create.content.kinetics.simpleRelays.encased;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.ShaftHalvesRenderState;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class EncasedCogRenderer
	extends KineticBlockEntityRenderer<SimpleKineticBlockEntity, ShaftHalvesRenderState> {

	private boolean large;

	public static EncasedCogRenderer small(BlockEntityRendererProvider.Context context) {
		return new EncasedCogRenderer(context, false);
	}

	public static EncasedCogRenderer large(BlockEntityRendererProvider.Context context) {
		return new EncasedCogRenderer(context, true);
	}

	public EncasedCogRenderer(BlockEntityRendererProvider.Context context, boolean large) {
		super(context);
		this.large = large;
	}

	@Override
	public ShaftHalvesRenderState createRenderState() {
		return new ShaftHalvesRenderState();
	}

	@Override
	protected void extractSafe(SimpleKineticBlockEntity be, ShaftHalvesRenderState state, float partialTicks,
		Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);
		state.clearHalves();
		if (state.visualized)
			return;

		BlockState blockState = be.getBlockState();
		Block block = blockState.getBlock();
		if (!(block instanceof IRotate def))
			return;

		Axis axis = getRotationAxisOf(be);
		BlockPos pos = be.getBlockPos();
		float angle = large ? BracketedKineticBlockEntityRenderer.getAngleForLargeCogShaft(be, axis)
			: getAngleForBe(be, pos, axis);

		for (Direction d : Iterate.directionsInAxis(axis)) {
			if (!def.hasShaftTowards(be.getLevel(), pos, blockState, d))
				continue;
			ShaftHalvesRenderState.Half half = state.nextHalf();
			half.direction = d;
			half.angle = angle;
		}
	}

	@Override
	protected void submitSafe(ShaftHalvesRenderState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);
		if (state.visualized)
			return;

		for (ShaftHalvesRenderState.Half half : state.activeHalves()) {
			SuperByteBuffer shaft =
				CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state.blockState, half.direction);
			kineticRotationTransform(shaft, state.rotationAxis, half.angle, state.color, state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), shaft);
		}
	}

	@Override
	protected SuperByteBuffer getRotatedModel(ShaftHalvesRenderState state) {
		BlockState blockState = state.renderedBlockState;
		return CachedBuffers.partialFacingVertical(
			large ? AllPartialModels.SHAFTLESS_LARGE_COGWHEEL : AllPartialModels.SHAFTLESS_COGWHEEL, blockState,
			Direction.fromAxisAndDirection(blockState.getValue(EncasedCogwheelBlock.AXIS), AxisDirection.POSITIVE));
	}

}
