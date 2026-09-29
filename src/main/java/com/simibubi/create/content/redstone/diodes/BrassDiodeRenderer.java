package com.simibubi.create.content.redstone.diodes;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.ColoredOverlayBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class BrassDiodeRenderer
	extends ColoredOverlayBlockEntityRenderer<BrassDiodeBlockEntity, ColoredOverlayBlockEntityRenderer.ColoredOverlayRenderState> {

	public BrassDiodeRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ColoredOverlayRenderState createRenderState() {
		return new ColoredOverlayRenderState();
	}

	@Override
	protected int getColor(BrassDiodeBlockEntity be, float partialTicks) {
		return Color.mixColors(0x2C0300, 0xCD0000, be.getProgress());
	}

	@Override
	protected SuperByteBuffer getOverlayBuffer(ColoredOverlayRenderState state) {
		return CachedBuffers.partial(AllPartialModels.FLEXPEATER_INDICATOR, state.blockState);
	}
}
