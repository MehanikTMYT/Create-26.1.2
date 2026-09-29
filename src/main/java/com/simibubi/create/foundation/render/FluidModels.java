package com.simibubi.create.foundation.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Sprites and tint of a fluid stack.
 *
 * <p>PORT(26.1): {@code IClientFluidTypeExtensions#getStillTexture/getFlowingTexture/getTintColor} are gone. Fluid
 * appearance is a baked {@link FluidModel} (still/flowing materials plus a {@link FluidTintSource}) looked up from the
 * model manager, so the sprites no longer need an atlas lookup.
 */
@OnlyIn(Dist.CLIENT)
public final class FluidModels {

	private FluidModels() {
	}

	public static FluidModel of(FluidStack stack) {
		return Minecraft.getInstance()
			.getModelManager()
			.getFluidStateModelSet()
			.get(stack.getFluid()
				.defaultFluidState());
	}

	public static TextureAtlasSprite still(FluidStack stack) {
		return of(stack).stillMaterial()
			.sprite();
	}

	public static TextureAtlasSprite flowing(FluidStack stack) {
		return of(stack).flowingMaterial()
			.sprite();
	}

	/** ARGB tint for the stack; opaque white when the fluid is untinted (the old {@code getTintColor} default). */
	public static int tint(FluidStack stack) {
		FluidTintSource tint = of(stack).fluidTintSource();
		return tint == null ? 0xFFFFFFFF : tint.colorAsStack(stack);
	}
}
