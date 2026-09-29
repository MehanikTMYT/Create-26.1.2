package com.simibubi.create.content.logistics.depot;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.Rotate;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.engine_room.flywheel.lib.transform.Translate;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.IntAttached;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class EjectorRenderer extends ShaftRenderer<EjectorBlockEntity, EjectorRenderer.State> {

	static final Vec3 pivot = VecHelper.voxelSpace(0, 11.25, 0.75);

	/** An item in mid-flight, with the arc position and spin it had when the frame was extracted. */
	public static class LaunchedItem {
		public final RenderedItem item = new RenderedItem();
		public Vec3 location = Vec3.ZERO;
		public boolean isPackage;
		public float time;
	}

	/**
	 * The lid, the items in the air, and the items still sitting in the ejector's depot.
	 *
	 * The depot part is the shared layout, so it lives on the same state the depot renderer fills.
	 */
	public static class State extends com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState {
		public final DepotItems items = new DepotItems();
		public boolean drawLid;
		public float lidAngle;
		public float facingAngle;
		public float ejectorYRot;
		public boolean hasDepotItems;
		public final List<LaunchedItem> launched = new ArrayList<>();
	}

	private final ItemModelResolver itemModelResolver;

	public EjectorRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * Launched items travel well beyond the ejector's own block, so it has always had to keep drawing
	 * once that block leaves the frustum.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected void extractSafe(EjectorBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.launched.clear();
		state.hasDepotItems = false;
		state.items.clear();

		float lidProgress = be.getLidProgress(partialTicks);
		state.lidAngle = lidProgress * 70;
		state.ejectorYRot = AngleHelper.horizontalAngle(be.getBlockState()
			.getValue(EjectorBlock.HORIZONTAL_FACING));
		state.facingAngle = AngleHelper.horizontalAngle(be.getFacing());
		state.drawLid = !VisualizationManager.supportsVisualization(be.getLevel());

		float maxTime = (float) (be.earlyTarget != null ? be.earlyTargetTime : be.launcher.getTotalFlyingTicks());
		Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());

		for (IntAttached<ItemStack> intAttached : be.launchedItems) {
			float time = intAttached.getFirst() + partialTicks;
			if (time > maxTime)
				continue;

			LaunchedItem launched = new LaunchedItem();
			launched.time = time;
			launched.location = be.getLaunchedItemLocation(time)
				.subtract(origin);
			launched.isPackage = PackageItem.isPackage(intAttached.getValue());
			launched.item.resolve(itemModelResolver, intAttached.getValue(), be.getLevel(), ItemDisplayContext.FIXED,
				0);
			if (launched.item.present)
				state.launched.add(launched);
		}

		DepotBehaviour behaviour = be.getBehaviour(DepotBehaviour.TYPE);
		if (behaviour == null || behaviour.isEmpty())
			return;

		state.hasDepotItems = true;
		DepotRenderer.extractItemsOf(be, state.items, partialTicks, cameraPosition, behaviour, itemModelResolver);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (state.drawLid) {
			SuperByteBuffer model = CachedBuffers.partial(AllPartialModels.EJECTOR_TOP, state.blockState);
			applyLidAngle(state.ejectorYRot, state.lidAngle, model);
			model.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), model);
		}

		var msr = TransformStack.of(ms);
		Vec3 itemRotOffset = VecHelper.voxelSpace(0, 2, -1);

		for (LaunchedItem launched : state.launched) {
			ms.pushPose();
			msr.translate(launched.location);
			msr.translate(itemRotOffset);

			if (launched.isPackage) {
				ms.translate(0, 4 / 16f, 0);
				ms.scale(1.5f, 1.5f, 1.5f);
				msr.rotateYDegrees(launched.time * 20);
			} else {
				ms.scale(.5f, .5f, .5f);
				msr.rotateYDegrees(state.facingAngle);
				msr.rotateXDegrees(launched.time * 40);
			}
			msr.translateBack(itemRotOffset);
			launched.item.submit(ms, collector, state.lightCoords);
			ms.popPose();
		}

		if (!state.hasDepotItems)
			return;

		ms.pushPose();
		applyLidAngle(state.ejectorYRot, state.lidAngle, msr);
		msr.center()
			.rotateYDegrees(-180 - state.ejectorYRot)
			.uncenter();
		DepotRenderer.submitItemsOf(state.items, ms, collector, state.lightCoords);
		ms.popPose();
	}

	static <T extends Translate<T> & Rotate<T>> void applyLidAngle(KineticBlockEntity be, float angle, T tr) {
		applyLidAngle(AngleHelper.horizontalAngle(be.getBlockState()
			.getValue(EjectorBlock.HORIZONTAL_FACING)), angle, tr);
	}

	static <T extends Translate<T> & Rotate<T>> void applyLidAngle(KineticBlockEntity be, Vec3 rotationOffset,
		float angle, T tr) {
		applyLidAngle(AngleHelper.horizontalAngle(be.getBlockState()
			.getValue(EjectorBlock.HORIZONTAL_FACING)), rotationOffset, angle, tr);
	}

	static <T extends Translate<T> & Rotate<T>> void applyLidAngle(float ejectorYRot, float angle, T tr) {
		applyLidAngle(ejectorYRot, pivot, angle, tr);
	}

	static <T extends Translate<T> & Rotate<T>> void applyLidAngle(float ejectorYRot, Vec3 rotationOffset, float angle,
		T tr) {
		tr.center()
			.rotateYDegrees(180 + ejectorYRot)
			.uncenter()
			.translate(rotationOffset)
			.rotateXDegrees(-angle)
			.translateBack(rotationOffset);
	}

	static void applyLidAngle(float ejectorYRot, float angle, SuperByteBuffer buffer) {
		applyLidAngle(ejectorYRot, pivot, angle, buffer);
	}

	static void applyLidAngle(float ejectorYRot, Vec3 rotationOffset, float angle, SuperByteBuffer buffer) {
		buffer.center()
			.rotateYDegrees(180 + ejectorYRot)
			.uncenter()
			.translate(rotationOffset)
			.rotateXDegrees(-angle)
			.translateBack(rotationOffset);
	}

}
