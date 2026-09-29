package com.simibubi.create.content.processing.basin;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.animation.AnimationTime;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.TankSegment;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.FluidRenderHelper;
import net.createmod.catnip.api.data.IntAttached;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

public class BasinRenderer extends SmartBlockEntityRenderer<BasinBlockEntity, BasinRenderer.State> {

	/** One band of fluid across the basin's surface. */
	public record FluidBand(FluidStack fluid, float xMin, float xMax, float yMax) {
	}

	/** One ingredient bobbing in the basin, or one result being thrown out of it. */
	public static class PlacedItem {
		public final RenderedItem item = new RenderedItem();
		public Vec3 position = Vec3.ZERO;
		public float yRot;
		public float xRot;
		public int copies = 1;
		public long jitterSeed;
		public int jitterSkips;
	}

	public static class State extends SmartBlockEntityRenderState {
		public final List<FluidBand> fluids = new ArrayList<>();
		public float fluidYMin = 2 / 16f;
		public float fluidZMin = 2 / 16f;
		public float fluidZMax = 14 / 16f;

		public float ingredientRotation;
		public final List<PlacedItem> ingredients = new ArrayList<>();
		public final List<PlacedItem> outputs = new ArrayList<>();
	}

	private final ItemModelResolver itemModelResolver;

	public BasinRenderer(BlockEntityRendererProvider.Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(BasinBlockEntity basin, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(basin, state, partialTicks, cameraPosition);

		state.fluids.clear();
		state.ingredients.clear();
		state.outputs.clear();

		float fluidLevel = extractFluids(basin, state, partialTicks);
		float level = Mth.clamp(fluidLevel - .3f, .125f, .6f);

		BlockPos pos = basin.getBlockPos();
		state.ingredientRotation = basin.ingredientRotation.getValue(partialTicks);

		Vec3 baseVector = new Vec3(.125, level, 0);

		IItemHandlerModifiable inv = basin.itemCapability;
		if (inv == null)
			inv = new ItemStackHandler();

		int itemCount = 0;
		for (int slot = 0; slot < inv.getSlots(); slot++)
			if (!inv.getStackInSlot(slot)
				.isEmpty())
				itemCount++;

		if (itemCount == 1)
			baseVector = new Vec3(0, level, 0);
		float anglePartition = 360f / itemCount;

		// The jitter random is shared across every ingredient copy, so each one records how far into the
		// sequence it starts rather than re-seeding.
		int jitterSkips = 0;

		for (int slot = 0; slot < inv.getSlots(); slot++) {
			ItemStack stack = inv.getStackInSlot(slot);
			if (stack.isEmpty())
				continue;

			PlacedItem placed = new PlacedItem();
			placed.item.resolve(itemModelResolver, stack, basin.getLevel(), ItemDisplayContext.GROUND, 0);

			float bob = 0;
			if (fluidLevel > 0)
				bob = (Mth.sin(AnimationTime.getRenderTime(basin.getLevel()) / 12f + anglePartition * itemCount) + 1.5f)
					* 1 / 32f;

			Vec3 itemPosition = VecHelper.rotate(baseVector, anglePartition * itemCount, Axis.Y);
			placed.position = new Vec3(itemPosition.x, itemPosition.y + bob, itemPosition.z);
			placed.yRot = anglePartition * itemCount + 35;
			placed.xRot = 65;
			placed.copies = stack.getCount() / 8 + 1;
			placed.jitterSeed = pos.hashCode();
			placed.jitterSkips = jitterSkips;
			jitterSkips += placed.copies * 3;

			if (placed.item.present)
				state.ingredients.add(placed);
			itemCount--;
		}

		BlockState blockState = basin.getBlockState();
		if (!(blockState.getBlock() instanceof BasinBlock))
			return;
		Direction direction = blockState.getValue(BasinBlock.FACING);
		if (direction == Direction.DOWN)
			return;

		Vec3 directionVec = Vec3.atLowerCornerOf(direction.getUnitVec3i());
		Vec3 outVec = VecHelper.getCenterOf(BlockPos.ZERO)
			.add(directionVec.scale(.55)
				.subtract(0, 1 / 2f, 0));
		boolean outToBasin = basin.getLevel()
			.getBlockState(basin.getBlockPos()
				.relative(direction))
			.getBlock() instanceof BasinBlock;

		for (IntAttached<ItemStack> intAttached : basin.visualizedOutputItems) {
			float progress = 1 - (intAttached.getFirst() - partialTicks) / BasinBlockEntity.OUTPUT_ANIMATION_TIME;
			if (!outToBasin && progress > .35f)
				continue;

			PlacedItem placed = new PlacedItem();
			placed.item.resolve(itemModelResolver, intAttached.getValue(), basin.getLevel(),
				ItemDisplayContext.GROUND, 0);
			if (!placed.item.present)
				continue;

			placed.position = outVec.add(0, Math.max(-.55f, -(progress * progress * 2)), 0)
				.add(directionVec.scale(progress * .5f));
			placed.yRot = AngleHelper.horizontalAngle(direction);
			placed.xRot = progress * 180;
			placed.copies = 1;
			state.outputs.add(placed);
		}
	}

	private float extractFluids(BasinBlockEntity basin, State state, float partialTicks) {
		SmartFluidTankBehaviour inputFluids = basin.getBehaviour(SmartFluidTankBehaviour.INPUT);
		SmartFluidTankBehaviour outputFluids = basin.getBehaviour(SmartFluidTankBehaviour.OUTPUT);
		SmartFluidTankBehaviour[] tanks = { inputFluids, outputFluids };

		float totalUnits = basin.getTotalFluidUnits(partialTicks);
		if (totalUnits < 1)
			return 0;

		float fluidLevel = Mth.clamp(totalUnits / 2000, 0, 1);
		fluidLevel = 1 - ((1 - fluidLevel) * (1 - fluidLevel));

		float xMin = 2 / 16f;
		float xMax = 2 / 16f;
		final float yMin = 2 / 16f;
		final float yMax = yMin + 12 / 16f * fluidLevel;

		state.fluidYMin = yMin;

		for (SmartFluidTankBehaviour behaviour : tanks) {
			if (behaviour == null)
				continue;
			for (TankSegment tankSegment : behaviour.getTanks()) {
				FluidStack renderedFluid = tankSegment.getRenderedFluid();
				if (renderedFluid.isEmpty())
					continue;
				float units = tankSegment.getTotalUnits(partialTicks);
				if (units < 1)
					continue;

				float partial = Mth.clamp(units / totalUnits, 0, 1);
				xMax += partial * 12 / 16f;
				state.fluids.add(new FluidBand(renderedFluid.copy(), xMin, xMax, yMax));
				xMin = xMax;
			}
		}

		return yMax;
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		for (FluidBand band : state.fluids)
			FluidRenderHelper.submitFluidBox(collector.order(0), band.fluid(), band.xMin(), state.fluidYMin,
				state.fluidZMin, band.xMax(), band.yMax(), state.fluidZMax, ms, state.lightCoords, false, false);

		ms.pushPose();
		ms.translate(.5, .2f, .5);
		TransformStack.of(ms)
			.rotateYDegrees(state.ingredientRotation);

		for (PlacedItem placed : state.ingredients)
			submitPlaced(state, placed, ms, collector, true);

		ms.popPose();

		for (PlacedItem placed : state.outputs)
			submitPlaced(state, placed, ms, collector, false);
	}

	private static void submitPlaced(State state, PlacedItem placed, PoseStack ms, SubmitNodeCollector collector,
		boolean jitter) {

		ms.pushPose();
		ms.translate(placed.position.x, placed.position.y, placed.position.z);
		TransformStack.of(ms)
			.rotateYDegrees(placed.yRot)
			.rotateXDegrees(placed.xRot);

		RandomSource r = null;
		if (jitter) {
			r = RandomSource.create(placed.jitterSeed);
			for (int skip = 0; skip < placed.jitterSkips; skip++)
				r.nextFloat();
		}

		for (int i = 0; i < placed.copies; i++) {
			ms.pushPose();
			if (r != null) {
				Vec3 vec = VecHelper.offsetRandomly(Vec3.ZERO, r, 1 / 16f);
				ms.translate(vec.x, vec.y, vec.z);
			}
			placed.item.submit(ms, collector, state.lightCoords);
			ms.popPose();
		}

		ms.popPose();
	}

	@Override
	public int getViewDistance() {
		return 16;
	}

}
