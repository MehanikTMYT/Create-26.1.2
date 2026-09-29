package com.simibubi.create.content.fluids.pump;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class PumpRenderer extends KineticBlockEntityRenderer<PumpBlockEntity, KineticBlockEntityRenderState> {

	@Override
	public KineticBlockEntityRenderState createRenderState() {
		return new KineticBlockEntityRenderState();
	}


	public PumpRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected SuperByteBuffer getRotatedModel(KineticBlockEntityRenderState state) {
		return CachedBuffers.partialFacing(AllPartialModels.MECHANICAL_PUMP_COG, state.renderedBlockState);
	}

}
