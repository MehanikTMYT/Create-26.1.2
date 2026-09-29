package com.simibubi.create.content.kinetics.crafter;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity.Phase;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.GroupedItems;
import net.createmod.catnip.api.math.Pointing;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class MechanicalCrafterRenderer
	extends SafeBlockEntityRenderer<MechanicalCrafterBlockEntity, MechanicalCrafterRenderer.State> {

	/** One ingredient in the crafting grid, with its place on that grid. */
	public static class GridItem {
		public final RenderedItem item = new RenderedItem();
		public int x;
		public int y;
		public int depthOffset;
	}

	/**
	 * Where the crafter is in its cycle, and what is sitting in its grid.
	 *
	 * The phase, the countdown and the grouped items all live on the block entity and change as it works,
	 * so every animation value is settled during extraction and only placements travel.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public Direction facing = Direction.NORTH;
		public Vec3 groupOffset = Vec3.ZERO;
		public float yRot;

		public boolean crafting;
		public float spacing = .5f;
		public float craftScale = 1;
		public Vec3 craftCentering = Vec3.ZERO;
		public final List<GridItem> gridItems = new ArrayList<>();

		public float resultSpin;
		public float resultScale;
		public final List<GridItem> resultItems = new ArrayList<>();

		public boolean drawCog;
		public boolean cogAlongX;
		public boolean drawLid;
		public boolean drawBelt;
		public boolean beltShifted;
		public float beltShift;
	}

	private final ItemModelResolver itemModelResolver;

	public MechanicalCrafterRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(MechanicalCrafterBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.gridItems.clear();
		state.resultItems.clear();

		BlockState blockState = be.getBlockState();
		Direction facing = blockState.getValue(HORIZONTAL_FACING);
		state.facing = facing;
		state.yRot = AngleHelper.horizontalAngle(facing);

		Vec3 vec = Vec3.atLowerCornerOf(facing.getUnitVec3i())
			.scale(.58)
			.add(.5, .5, .5);
		if (be.phase == Phase.EXPORTING) {
			Direction targetDirection = MechanicalCrafterBlock.getTargetDirection(blockState);
			float progress = Mth.clamp((1000 - be.countDown + be.getCountDownSpeed() * partialTicks) / 1000f, 0, 1);
			vec = vec.add(Vec3.atLowerCornerOf(targetDirection.getUnitVec3i())
				.scale(progress * .75f));
		}
		state.groupOffset = vec;

		extractItems(be, state, partialTicks);
		extractFast(be, state);
	}

	private void extractItems(MechanicalCrafterBlockEntity be, State state, float partialTicks) {
		state.crafting = false;
		state.craftScale = 1;
		state.craftCentering = Vec3.ZERO;
		state.spacing = .5f;

		if (be.phase == Phase.IDLE) {
			ItemStack stack = be.getInventory()
				.getItem(0);
			if (stack.isEmpty())
				return;
			GridItem single = new GridItem();
			single.item.resolve(itemModelResolver, stack, be.getLevel(), ItemDisplayContext.FIXED, 0);
			if (single.item.present)
				state.gridItems.add(single);
			return;
		}

		GroupedItems items = be.groupedItems;
		float distance = .5f;

		if (be.phase == Phase.CRAFTING) {
			items = be.groupedItemsBeforeCraft;
			items.calcStats();
			float progress = Mth.clamp((2000 - be.countDown + be.getCountDownSpeed() * partialTicks) / 1000f, 0, 1);
			float earlyProgress = Mth.clamp(progress * 2, 0, 1);
			float lateProgress = Mth.clamp(progress * 2 - 1, 0, 1);
			state.crafting = true;
			state.craftScale = 1 - lateProgress;
			state.craftCentering =
				new Vec3(-items.minX + (-items.width + 1) / 2f, -items.minY + (-items.height + 1) / 2f, 0)
					.scale(earlyProgress);
			distance += (-4 * (progress - .5f) * (progress - .5f) + 1) * .25f;
		}

		state.spacing = distance;

		boolean onlyRenderFirst = be.phase == Phase.INSERTING || be.phase == Phase.CRAFTING && be.countDown < 1000;

		int offset = 0;
		if (be.phase == Phase.EXPORTING && be.getBlockState()
			.hasProperty(MechanicalCrafterBlock.POINTING)) {
			Pointing value = be.getBlockState()
				.getValue(MechanicalCrafterBlock.POINTING);
			offset = value == Pointing.UP ? -1 : value == Pointing.LEFT ? 2 : value == Pointing.RIGHT ? -2 : 1;
		}
		final int depthOffset = offset;

		items.grid.forEach((pair, stack) -> {
			if (onlyRenderFirst && (pair.getLeft()
				.intValue() != 0
				|| pair.getRight()
					.intValue() != 0))
				return;
			GridItem gridItem = new GridItem();
			gridItem.item.resolve(itemModelResolver, stack, be.getLevel(), ItemDisplayContext.FIXED, 0);
			if (!gridItem.item.present)
				return;
			gridItem.x = pair.getKey();
			gridItem.y = pair.getValue();
			gridItem.depthOffset = depthOffset;
			state.gridItems.add(gridItem);
		});

		if (be.phase != Phase.CRAFTING)
			return;

		GroupedItems result = be.groupedItems;
		float progress = Mth.clamp((1000 - be.countDown + be.getCountDownSpeed() * partialTicks) / 1000f, 0, 1);
		float earlyProgress = Mth.clamp(progress * 2, 0, 1);
		float lateProgress = Mth.clamp(progress * 2 - 1, 0, 1);
		state.resultSpin = earlyProgress * 2 * 360;
		state.resultScale = (earlyProgress * 1.125f) * (1 + (1 - lateProgress) * .125f);

		result.grid.forEach((pair, stack) -> {
			if (pair.getLeft()
				.intValue() != 0
				|| pair.getRight()
					.intValue() != 0)
				return;
			GridItem gridItem = new GridItem();
			gridItem.item.resolve(itemModelResolver, stack, be.getLevel(), ItemDisplayContext.FIXED, 0);
			if (gridItem.item.present)
				state.resultItems.add(gridItem);
		});
	}

	private static void extractFast(MechanicalCrafterBlockEntity be, State state) {
		BlockState blockState = be.getBlockState();

		state.drawCog = !VisualizationManager.supportsVisualization(be.getLevel());
		if (state.drawCog) {
			state.cogAlongX = blockState.getValue(HORIZONTAL_FACING)
				.getAxis() == Direction.Axis.X;
			state.rotationAxis = KineticBlockEntityRenderer.getRotationAxisOf(be);
			state.angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), state.rotationAxis);
			state.color = KineticBlockEntityRenderer.getKineticColor(be);
		}

		state.drawLid = (be.covered || be.phase != Phase.IDLE) && be.phase != Phase.CRAFTING
			&& be.phase != Phase.INSERTING;

		Direction targetDirection = MechanicalCrafterBlock.getTargetDirection(blockState);
		BlockPos pos = be.getBlockPos();
		state.drawBelt =
			MechanicalCrafterBlock.isValidTarget(be.getLevel(), pos.relative(targetDirection), blockState);

		state.beltShifted = state.drawBelt && be.phase == Phase.EXPORTING;
		if (state.beltShifted) {
			int textureIndex = (int) ((be.getCountDownSpeed() / 128f * AnimationTickHolder.getTicks()));
			state.beltShift = (textureIndex % 4) / 4f;
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		ms.pushPose();
		ms.translate(state.groupOffset.x, state.groupOffset.y, state.groupOffset.z);
		ms.scale(1 / 2f, 1 / 2f, 1 / 2f);
		ms.mulPose(Axis.YP.rotationDegrees(state.yRot));
		submitItems(state, ms, collector);
		ms.popPose();

		submitFast(state, ms, collector);
	}

	private static void submitItems(State state, PoseStack ms, SubmitNodeCollector collector) {
		ms.pushPose();

		if (state.crafting) {
			ms.scale(state.craftScale, state.craftScale, state.craftScale);
			ms.translate(state.craftCentering.x * .5f, state.craftCentering.y * .5f, 0);
		}

		for (GridItem gridItem : state.gridItems) {
			ms.pushPose();
			ms.translate(gridItem.x * state.spacing, gridItem.y * state.spacing, 0);
			TransformStack.of(ms)
				.rotateYDegrees(180)
				.translate(0, 0, (gridItem.x + gridItem.y * 3 + gridItem.depthOffset * 9) / 1024f);
			gridItem.item.submit(ms, collector, state.lightCoords);
			ms.popPose();
		}

		ms.popPose();

		if (state.resultItems.isEmpty())
			return;

		ms.pushPose();
		ms.mulPose(Axis.ZP.rotationDegrees(state.resultSpin));
		ms.scale(state.resultScale, state.resultScale, state.resultScale);
		for (GridItem gridItem : state.resultItems) {
			ms.pushPose();
			ms.mulPose(Axis.YP.rotationDegrees(180));
			gridItem.item.submit(ms, collector, state.lightCoords);
			ms.popPose();
		}
		ms.popPose();
	}

	private static void submitFast(State state, PoseStack ms, SubmitNodeCollector collector) {
		BlockState blockState = state.blockState;

		if (state.drawCog) {
			SuperByteBuffer superBuffer = CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, blockState);
			KineticBlockEntityRenderer.kineticRotationTransform(superBuffer, state.rotationAxis, state.angle,
				state.color, state.lightCoords);
			superBuffer.rotateCentered((float) (state.cogAlongX ? Math.PI / 2 : 0), Direction.UP);
			superBuffer.rotateCentered((float) (Math.PI / 2), Direction.EAST);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), superBuffer);
		}

		if (state.drawLid)
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
				renderAndTransform(AllPartialModels.MECHANICAL_CRAFTER_LID, blockState).light(state.lightCoords));

		if (state.drawBelt) {
			SuperByteBuffer beltBuffer = renderAndTransform(AllPartialModels.MECHANICAL_CRAFTER_BELT, blockState);
			if (state.beltShifted)
				beltBuffer.shiftUVtoSheet(AllSpriteShifts.CRAFTER_THINGIES, state.beltShift, 0, 1);
			beltBuffer.light(state.lightCoords);
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), beltBuffer);

			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
				renderAndTransform(AllPartialModels.MECHANICAL_CRAFTER_BELT_FRAME, blockState)
					.light(state.lightCoords));
			return;
		}

		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(),
			renderAndTransform(AllPartialModels.MECHANICAL_CRAFTER_ARROW, blockState).light(state.lightCoords));
	}

	private static SuperByteBuffer renderAndTransform(PartialModel renderBlock, BlockState crafterState) {
		SuperByteBuffer buffer = CachedBuffers.partial(renderBlock, crafterState);
		float xRot = crafterState.getValue(MechanicalCrafterBlock.POINTING)
			.getXRotation();
		float yRot = AngleHelper.horizontalAngle(crafterState.getValue(HORIZONTAL_FACING));
		buffer.rotateCentered((float) ((yRot + 90) / 180 * Math.PI), Direction.UP);
		buffer.rotateCentered((float) ((xRot) / 180 * Math.PI), Direction.EAST);
		return buffer;
	}

}
