package com.simibubi.create.content.logistics.packager;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class PackagerRenderer extends SmartBlockEntityRenderer<PackagerBlockEntity, PackagerRenderer.State> {

	/** The hatch, the tray sliding out, and the box riding on it. */
	public static class State extends SmartBlockEntityRenderState {
		public boolean drawMachine;
		public PartialModel hatchModel;
		public PartialModel trayModel;
		public Direction facing = Direction.NORTH;
		public float trayOffset;
		public final RenderedItem box = new RenderedItem();
	}

	private final ItemModelResolver itemModelResolver;

	public PackagerRenderer(Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(PackagerBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.box.clear();
		BlockState blockState = be.getBlockState();
		state.facing = blockState.getValue(PackagerBlock.FACING)
			.getOpposite();
		state.trayOffset = be.getTrayOffset(partialTicks);

		state.drawMachine = !VisualizationManager.supportsVisualization(be.getLevel());
		if (state.drawMachine) {
			state.hatchModel = getHatchModel(be);
			state.trayModel = getTrayModel(blockState);
		}

		ItemStack renderedBox = be.getRenderedBox();
		if (!renderedBox.isEmpty())
			state.box.resolve(itemModelResolver, renderedBox, be.getLevel(), ItemDisplayContext.FIXED, 0);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		Direction facing = state.facing;

		if (state.drawMachine) {
			SuperByteBuffer hatch = CachedBuffers.partial(state.hatchModel, state.blockState);
			hatch.translate(Vec3.atLowerCornerOf(facing.getUnitVec3i())
				.scale(.49999f))
				.rotateYCenteredDegrees(AngleHelper.horizontalAngle(facing))
				.rotateXCenteredDegrees(AngleHelper.verticalAngle(facing))
				.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), hatch);

			SuperByteBuffer tray = CachedBuffers.partial(state.trayModel, state.blockState);
			tray.translate(Vec3.atLowerCornerOf(facing.getUnitVec3i())
				.scale(state.trayOffset))
				.rotateYCenteredDegrees(facing.toYRot())
				.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(), tray);
		}

		if (!state.box.present)
			return;

		ms.pushPose();
		TransformStack.of(ms)
			.translate(Vec3.atLowerCornerOf(facing.getUnitVec3i())
				.scale(state.trayOffset))
			.translate(.5f, .5f, .5f)
			.rotateYDegrees(facing.toYRot())
			.translate(0, 2 / 16f, 0)
			.scale(1.49f, 1.49f, 1.49f);
		state.box.submit(ms, collector, state.lightCoords);
		ms.popPose();
	}

	public static PartialModel getTrayModel(BlockState blockState) {
		return AllBlocks.PACKAGER.has(blockState) ? AllPartialModels.PACKAGER_TRAY_REGULAR
			: AllPartialModels.PACKAGER_TRAY_DEFRAG;
	}

	public static PartialModel getHatchModel(PackagerBlockEntity be) {
		return isHatchOpen(be) ? AllPartialModels.PACKAGER_HATCH_OPEN : AllPartialModels.PACKAGER_HATCH_CLOSED;
	}

	public static boolean isHatchOpen(PackagerBlockEntity be) {
		return be.animationTicks > (be.animationInward ? 1 : 5)
			&& be.animationTicks < PackagerBlockEntity.CYCLE - (be.animationInward ? 5 : 1);
	}

}
