package com.simibubi.create.content.logistics.chute;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.chute.ChuteBlock.Shape;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ChuteRenderer extends SafeBlockEntityRenderer<ChuteBlockEntity, ChuteRenderer.State> {

	/**
	 * The single item falling through a chute.
	 *
	 * Kept apart from the render state it sits in because two renderers draw it - the plain chute and the
	 * smart one - and those two sit on different bases, so the shared part is a field rather than a
	 * shared superclass.
	 */
	public static class ChuteItem {
		public final RenderedItem item = new RenderedItem();
		public float itemPosition;
		public boolean isPackage;
	}

	public static class State extends CreateBlockEntityRenderState {
		public final ChuteItem chuteItem = new ChuteItem();
	}

	private final ItemModelResolver itemModelResolver;

	public ChuteRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(ChuteBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.chuteItem.item.clear();

		if (be.item.isEmpty())
			return;
		BlockState blockState = be.getBlockState();
		if (blockState.getValue(ChuteBlock.FACING) != Direction.DOWN)
			return;
		if (blockState.getValue(ChuteBlock.SHAPE) != Shape.WINDOW
			&& (be.bottomPullDistance == 0 || be.itemPosition.getValue(partialTicks) > .5f))
			return;

		extractItem(be, state.chuteItem, partialTicks, itemModelResolver);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		submitItem(state.chuteItem, ms, collector, state.lightCoords);
	}

	/** Resolves the carried item and where along the chute it has got to. */
	public static void extractItem(ChuteBlockEntity be, ChuteItem out, float partialTicks,
		ItemModelResolver resolver) {
		out.item.clear();
		if (be.item.isEmpty())
			return;

		out.itemPosition = be.itemPosition.getValue(partialTicks);
		out.isPackage = PackageItem.isPackage(be.item);
		out.item.resolve(resolver, be.item, be.getLevel(), ItemDisplayContext.FIXED, 0);
	}

	/** Places the carried item. Packages ride upright; everything else tumbles as it falls. */
	public static void submitItem(ChuteItem chuteItem, PoseStack ms, SubmitNodeCollector collector, int light) {
		if (!chuteItem.item.present)
			return;

		var msr = TransformStack.of(ms);
		ms.pushPose();
		msr.center();
		float itemScale = .5f;
		float itemPosition = chuteItem.itemPosition;
		ms.translate(0, -.5 + itemPosition, 0);
		if (chuteItem.isPackage) {
			ms.scale(1.5f, 1.5f, 1.5f);
		} else {
			ms.scale(itemScale, itemScale, itemScale);
			msr.rotateXDegrees(itemPosition * 180);
			msr.rotateYDegrees(itemPosition * 180);
		}
		chuteItem.item.submit(ms, collector, light);
		ms.popPose();
	}

}
