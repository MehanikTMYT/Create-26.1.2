package com.simibubi.create.content.schematics.cannon;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBelt;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBlockState;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForEntity;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SchematicannonRenderer
	extends SafeBlockEntityRenderer<SchematicannonBlockEntity, SchematicannonRenderer.State> {

	/**
	 * One block or item in mid-flight.
	 *
	 * A launched block is resolved through the block model resolver - the standard 26.1.2 path for
	 * drawing a loose block state - rather than the removed single-block renderer.
	 */
	public static class Launched {
		public final BlockModelRenderState block = new BlockModelRenderState();
		public final RenderedItem item = new RenderedItem();
		public boolean isBlock;
		public Vec3 location = Vec3.ZERO;
		public float spin;
	}

	public static class State extends CreateBlockEntityRenderState {
		public boolean drawCannon;
		public double yaw;
		public double pitch;
		public double recoil;
		public final List<Launched> launched = new ArrayList<>();
	}

	private final BlockModelResolver blockModelResolver;
	private final ItemModelResolver itemModelResolver;
	private final BlockDisplayContext blockDisplayContext = BlockDisplayContext.create();

	public SchematicannonRenderer(BlockEntityRendererProvider.Context context) {
		blockModelResolver = context.blockModelResolver();
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * Launched blocks fly the whole way to the build site, far beyond the cannon's own block.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}

	@Override
	protected void extractSafe(SchematicannonBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.launched.clear();
		state.drawCannon = false;

		if (!be.flyingBlocks.isEmpty())
			extractLaunchedBlocks(be, state, partialTicks);

		if (VisualizationManager.supportsVisualization(be.getLevel()))
			return;

		BlockPos pos = be.getBlockPos();
		double[] cannonAngles = getCannonAngles(be, pos, partialTicks);

		state.drawCannon = true;
		state.yaw = cannonAngles[0];
		state.pitch = cannonAngles[1];
		state.recoil = getRecoil(be, partialTicks);
	}

	private void extractLaunchedBlocks(SchematicannonBlockEntity be, State state, float partialTicks) {
		for (LaunchedItem launched : be.flyingBlocks) {
			if (launched.ticksRemaining == 0)
				continue;

			// Calculate position of flying block
			Vec3 start = Vec3.atCenterOf(be.getBlockPos()
				.above());
			Vec3 target = Vec3.atCenterOf(launched.target);
			Vec3 distance = target.subtract(start);
			double yDifference = target.y - start.y;
			double throwHeight = Math.sqrt(distance.lengthSqr()) * .6f + yDifference;
			Vec3 cannonOffset = distance.add(0, throwHeight, 0)
				.normalize()
				.scale(2);
			start = start.add(cannonOffset);
			yDifference = target.y - start.y;

			float progress =
				((float) launched.totalTicks - (launched.ticksRemaining + 1 - partialTicks)) / launched.totalTicks;
			Vec3 blockLocationXZ = target.subtract(start)
				.scale(progress)
				.multiply(1, 0, 1);

			// Height is determined through a bezier curve
			float t = progress;
			double yOffset = 2 * (1 - t) * t * throwHeight + t * t * yDifference;
			Vec3 blockLocation = blockLocationXZ.add(0.5, yOffset + 1.5, 0.5)
				.add(cannonOffset);

			Launched entry = new Launched();
			entry.location = blockLocation;
			entry.spin = 360 * t;

			if (launched instanceof ForBlockState) {
				// A belt flies as a shaft, the way it always has
				BlockState blockState = launched instanceof ForBelt ? AllBlocks.SHAFT.getDefaultState()
					: ((ForBlockState) launched).state;
				blockModelResolver.update(entry.block, blockState, blockDisplayContext);
				entry.isBlock = true;
			} else if (launched instanceof ForEntity) {
				entry.item.resolve(itemModelResolver, launched.stack, be.getLevel(), ItemDisplayContext.GROUND, 0);
				if (!entry.item.present)
					continue;
			} else {
				continue;
			}

			state.launched.add(entry);

			// Launch puff. Spawning particles is a level write, and belongs with the rest of the reads.
			if (launched.ticksRemaining == launched.totalTicks && be.firstRenderTick) {
				Vec3 puffFrom = start.subtract(.5, .5, .5);
				be.firstRenderTick = false;
				for (int i = 0; i < 10; i++) {
					RandomSource r = be.getLevel()
						.getRandom();
					double sX = cannonOffset.x * .01f;
					double sY = (cannonOffset.y + 1) * .01f;
					double sZ = cannonOffset.z * .01f;
					double rX = r.nextFloat() - sX * 40;
					double rY = r.nextFloat() - sY * 40;
					double rZ = r.nextFloat() - sZ * 40;
					be.getLevel()
						.addParticle(ParticleTypes.CLOUD, puffFrom.x + rX, puffFrom.y + rY, puffFrom.z + rZ, sX, sY,
							sZ);
				}
			}
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		submitLaunchedBlocks(state, ms, collector);

		if (!state.drawCannon)
			return;

		BlockState blockState = state.blockState;
		int light = state.lightCoords;

		ms.pushPose();

		SuperByteBuffer connector = CachedBuffers.partial(AllPartialModels.SCHEMATICANNON_CONNECTOR, blockState);
		connector.translate(.5f, 0, .5f);
		connector.rotate((float) ((state.yaw + 90) / 180 * Math.PI), Direction.UP);
		connector.translate(-.5f, 0, -.5f);
		connector.light(light);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), connector);

		SuperByteBuffer pipe = CachedBuffers.partial(AllPartialModels.SCHEMATICANNON_PIPE, blockState);
		pipe.translate(.5f, 15 / 16f, .5f);
		pipe.rotate((float) ((state.yaw + 90) / 180 * Math.PI), Direction.UP);
		pipe.rotate((float) (state.pitch / 180 * Math.PI), Direction.SOUTH);
		pipe.translate(-.5f, -15 / 16f, -.5f);
		pipe.translate(0, -state.recoil / 100, 0);
		pipe.light(light);
		SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), pipe);

		ms.popPose();
	}

	private static void submitLaunchedBlocks(State state, PoseStack ms, SubmitNodeCollector collector) {
		for (Launched entry : state.launched) {
			ms.pushPose();
			ms.translate(entry.location.x, entry.location.y, entry.location.z);
			ms.translate(.125f, .125f, .125f);
			ms.mulPose(Axis.YP.rotationDegrees(entry.spin));
			ms.mulPose(Axis.XP.rotationDegrees(entry.spin));
			ms.translate(-.125f, -.125f, -.125f);

			if (entry.isBlock) {
				float scale = .3f;
				ms.scale(scale, scale, scale);
				entry.block.submit(ms, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			} else {
				float scale = 1.2f;
				ms.scale(scale, scale, scale);
				entry.item.submit(ms, collector, state.lightCoords);
			}

			ms.popPose();
		}
	}

	public static double[] getCannonAngles(SchematicannonBlockEntity blockEntity, BlockPos pos, float partialTicks) {
		double yaw;
		double pitch;
		BlockPos target = blockEntity.printer.getCurrentTarget();

		if (target != null) {
			// Calculate Angle of Cannon
			Vec3 diff = Vec3.atLowerCornerOf(target.subtract(pos));

			if (blockEntity.previousTarget != null) {
				diff = (Vec3.atLowerCornerOf(blockEntity.previousTarget)
					.add(Vec3.atLowerCornerOf(target.subtract(blockEntity.previousTarget))
						.scale(partialTicks))).subtract(Vec3.atLowerCornerOf(pos));
			}

			double diffX = diff.x();
			double diffZ = diff.z();
			yaw = Mth.atan2(diffX, diffZ);
			yaw = yaw / Math.PI * 180;

			float distance = Mth.sqrt((float) (diffX * diffX + diffZ * diffZ));
			double yOffset = 0 + distance * 2f;
			pitch = Mth.atan2(distance, diff.y() * 3 + yOffset);
			pitch = pitch / Math.PI * 180 + 10;

		} else {
			yaw = blockEntity.defaultYaw;
			pitch = 40;
		}

		return new double[] { yaw, pitch };
	}

	public static double getRecoil(SchematicannonBlockEntity blockEntity, float partialTicks) {
		double recoil = 0;
		for (LaunchedItem launched : blockEntity.flyingBlocks) {
			if (launched.ticksRemaining == 0)
				continue;
			// Apply Recoil if block was just launched
			if ((launched.ticksRemaining + 1 - partialTicks) > launched.totalTicks - 10)
				recoil = Math.max(recoil, (launched.ticksRemaining + 1 - partialTicks) - launched.totalTicks + 10);
		}
		return recoil;
	}

}
