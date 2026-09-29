package com.simibubi.create.content.kinetics.base;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A kinetic block that shows a plain shaft rather than its own model.
 *
 * Nothing else about the kinetic contract changes, so the base keeps both type parameters and its
 * subclasses name whichever render state they need.
 */
public abstract class ShaftRenderer<T extends KineticBlockEntity, S extends KineticBlockEntityRenderState>
	extends KineticBlockEntityRenderer<T, S> {

	public ShaftRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected BlockState getRenderedBlockState(T be) {
		return shaft(getRotationAxisOf(be));
	}

	/** The plain case, for the many shafts that need nothing beyond the kinetic state. */
	public static class Plain extends ShaftRenderer<KineticBlockEntity, KineticBlockEntityRenderState> {

		public Plain(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public KineticBlockEntityRenderState createRenderState() {
			return new KineticBlockEntityRenderState();
		}
	}

}
