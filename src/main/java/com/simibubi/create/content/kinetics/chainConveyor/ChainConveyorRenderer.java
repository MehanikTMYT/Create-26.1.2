package com.simibubi.create.content.kinetics.chainConveyor;

import java.util.List;
import java.util.Map.Entry;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity.ConnectionStats;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage.ChainConveyorPackagePhysicsData;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.render.RenderTypes;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import com.simibubi.create.foundation.animation.AnimationTime;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.math.VecHelper;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ChainConveyorRenderer
	extends KineticBlockEntityRenderer<ChainConveyorBlockEntity, ChainConveyorRenderer.State> {

	public static final Identifier CHAIN_LOCATION = Identifier.withDefaultNamespace("textures/block/chain.png");
	public static final int MIP_DISTANCE = 48;

	/** One run of chain between this conveyor and a neighbour. */
	public record Chain(float yaw, float pitch, Vec3 startOffset, float length, int light1, int light2, boolean far,
		boolean drawGuard) {
	}

	/** One package riding the chain, with the sway it had when the frame was extracted. */
	public record Box(Identifier modelKey, Vec3 offset, float yaw, float zRot, float xRot, boolean flipped,
		float hookDistance, int light) {
	}

	/**
	 * The wheel, the chains it drives, and the packages hanging from them.
	 *
	 * Every package's sway is integrated by its own physics data, and each chain samples the light at both
	 * of its ends, so all of it is settled while the level is readable.
	 */
	public static class State extends KineticBlockEntityRenderState {
		public boolean drawWheel;
		public float animation;
		public final java.util.List<Chain> chains = new java.util.ArrayList<>();
		public final java.util.List<Box> boxes = new java.util.ArrayList<>();
	}

	public ChainConveyorRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(ChainConveyorBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.chains.clear();
		state.boxes.clear();

		BlockPos pos = be.getBlockPos();
		extractChains(be, state, cameraPosition);

		state.drawWheel = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.drawWheel)
			return;

		for (ChainConveyorPackage box : be.loopingPackages)
			extractBox(be, state, pos, box, partialTicks);
		for (Entry<BlockPos, List<ChainConveyorPackage>> entry : be.travellingPackages.entrySet())
			for (ChainConveyorPackage box : entry.getValue())
				extractBox(be, state, pos, box, partialTicks);
	}

	private void extractBox(ChainConveyorBlockEntity be, State state, BlockPos pos, ChainConveyorPackage box,
		float partialTicks) {

		if (box.worldPosition == null)
			return;
		if (box.item == null || box.item.isEmpty())
			return;

		ChainConveyorPackagePhysicsData physicsData = box.physicsData(be.getLevel());
		if (physicsData.prevPos == null)
			return;

		Vec3 position = physicsData.prevPos.lerp(physicsData.pos, partialTicks);
		Vec3 targetPosition = physicsData.prevTargetPos.lerp(physicsData.targetPos, partialTicks);
		float yaw = AngleHelper.angleLerp(partialTicks, physicsData.prevYaw, physicsData.yaw);

		Vec3 offset =
			new Vec3(targetPosition.x - pos.getX(), targetPosition.y - pos.getY(), targetPosition.z - pos.getZ());

		BlockPos containingPos = BlockPos.containing(position);
		Level level = be.getLevel();
		int light = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, containingPos),
			level.getBrightness(LightLayer.SKY, containingPos));

		if (physicsData.modelKey == null) {
			Identifier key = BuiltInRegistries.ITEM.getKey(box.item.getItem());
			if (key == BuiltInRegistries.ITEM.getDefaultKey())
				return;
			physicsData.modelKey = key;
		}

		Vec3 dangleDiff = VecHelper.rotate(targetPosition.add(0, 0.5, 0)
			.subtract(position), -yaw, Axis.Y);
		float zRot = Mth.wrapDegrees((float) Mth.atan2(-dangleDiff.x, dangleDiff.y) * Mth.RAD_TO_DEG) / 2;
		float xRot = Mth.wrapDegrees((float) Mth.atan2(dangleDiff.z, dangleDiff.y) * Mth.RAD_TO_DEG) / 2;
		zRot = Mth.clamp(zRot, -25, 25);
		xRot = Mth.clamp(xRot, -25, 25);

		state.boxes.add(new Box(physicsData.modelKey, offset, yaw, zRot, xRot, physicsData.flipped,
			PackageItem.getHookDistance(box.item), light));
	}

	private void extractChains(ChainConveyorBlockEntity be, State state, Vec3 cameraPosition) {
		float time = AnimationTime.getRenderTime(be.getLevel()) / (360f / Math.abs(be.getSpeed()));
		time %= 1;
		if (time < 0)
			time += 1;
		state.animation = time - 0.5f;

		boolean drawGuard = !VisualizationManager.supportsVisualization(be.getLevel());
		Level level = be.getLevel();
		BlockPos tilePos = be.getBlockPos();

		for (BlockPos blockPos : be.connections) {
			ConnectionStats stats = be.connectionStats.get(blockPos);
			if (stats == null)
				continue;

			Vec3 diff = stats.end()
				.subtract(stats.start());
			double yaw = (float) Mth.RAD_TO_DEG * Mth.atan2(diff.x, diff.z);
			double pitch = (float) Mth.RAD_TO_DEG * Mth.atan2(diff.y, diff.multiply(1, 0, 1)
				.length());

			Vec3 startOffset = stats.start()
				.subtract(Vec3.atCenterOf(tilePos));

			int light1 = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, tilePos),
				level.getBrightness(LightLayer.SKY, tilePos));
			int light2 = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, tilePos.offset(blockPos)),
				level.getBrightness(LightLayer.SKY, tilePos.offset(blockPos)));

			// Far chains drop to a single mip-friendly strip. The camera position is a frame input now, so
			// the test reads it rather than the dispatcher.
			boolean far = Minecraft.getInstance().level == level && !cameraPosition.closerThan(Vec3.atCenterOf(tilePos)
				.add(blockPos.getX() / 2f, blockPos.getY() / 2f, blockPos.getZ() / 2f), MIP_DISTANCE);

			state.chains.add(new Chain((float) yaw, (float) pitch, startOffset, stats.chainLength(), light1, light2,
				far, drawGuard));
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		for (Chain chain : state.chains) {
			if (chain.drawGuard()) {
				SuperByteBuffer guard =
					CachedBuffers.partial(AllPartialModels.CHAIN_CONVEYOR_GUARD, state.blockState);
				guard.center();
				guard.rotateYDegrees(chain.yaw());
				guard.uncenter();
				guard.light(state.lightCoords);
				SuperBufferSubmit.submit(collector, ms,
					net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), guard);
			}

			ms.pushPose();
			var chainStack = TransformStack.of(ms);
			chainStack.center();
			chainStack.translate(chain.startOffset());
			chainStack.rotateYDegrees(chain.yaw());
			chainStack.rotateXDegrees(90 - chain.pitch());
			chainStack.rotateYDegrees(45);
			chainStack.translate(0, 8 / 16f, 0);
			chainStack.uncenter();
			submitChain(ms, collector, state.animation, chain.length(), chain.light1(), chain.light2(), chain.far());
			ms.popPose();
		}

		if (!state.drawWheel)
			return;

		SuperBufferSubmit.submit(collector, ms,
			net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(),
			CachedBuffers.partial(AllPartialModels.CHAIN_CONVEYOR_WHEEL, state.blockState)
				.light(state.lightCoords));

		for (Box box : state.boxes)
			submitBox(state, box, ms, collector);
	}

	private static void submitBox(State state, Box box, PoseStack ms, SubmitNodeCollector collector) {
		// The rigging and the parcel are two independent draws, so each cuts its own buffer.
		for (boolean rig : new boolean[] { true, false }) {
			SuperByteBuffer buf = CachedBuffers.partial(
				rig ? AllPartialModels.PACKAGE_RIGGING.get(box.modelKey())
					: AllPartialModels.PACKAGES.get(box.modelKey()),
				state.blockState);

			buf.translate(box.offset());
			buf.translate(0, 10 / 16f, 0);
			buf.rotateYDegrees(box.yaw());
			buf.rotateZDegrees(box.zRot());
			buf.rotateXDegrees(box.xRot());
			if (box.flipped() && rig)
				buf.rotateYDegrees(180);
			buf.uncenter();
			buf.translate(0, -box.hookDistance() + 7 / 16f, 0);
			buf.light(box.light());

			SuperBufferSubmit.submit(collector, ms,
				net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock(), buf);
		}
	}

	/** The chain strip is hand-built geometry, so it goes through the custom-geometry bridge. */
	public static void submitChain(PoseStack ms, SubmitNodeCollector collector, float animation, float length,
		int light1, int light2, boolean far) {
		float radius = far ? 1f / 16f : 1.5f / 16f;
		float minV = far ? 0 : animation;
		float maxV = far ? 1 / 16f : length + minV;
		float minU = far ? 3 / 16f : 0;
		float maxU = far ? 4 / 16f : 3 / 16f;

		ms.pushPose();
		ms.translate(0.5D, 0.0D, 0.5D);

		collector.submitCustomGeometry(ms, RenderTypes.chain(CHAIN_LOCATION), (pose, vc) -> {
			PoseStack snapshot = new PoseStack();
			snapshot.last()
				.set(pose);
			renderPart(snapshot, vc, length, 0.0F, radius, radius, 0.0F, -radius, 0.0F, 0.0F, -radius, minU, maxU,
				minV, maxV, light1, light2, far);
		});

		ms.popPose();
	}

	private static void renderPart(PoseStack pPoseStack, VertexConsumer pConsumer, float pMaxY, float pX0, float pZ0,
		float pX1, float pZ1, float pX2, float pZ2, float pX3, float pZ3, float pMinU, float pMaxU, float pMinV,
		float pMaxV, int light1, int light2, boolean far) {
		PoseStack.Pose posestack$pose = pPoseStack.last();
		Matrix4f matrix4f = posestack$pose.pose();

		float uO = far ? 0f : 3 / 16f;
		renderQuad(matrix4f, posestack$pose, pConsumer, 0, pMaxY, pX0, pZ0, pX3, pZ3, pMinU, pMaxU, pMinV, pMaxV, light1,
			light2);
		renderQuad(matrix4f, posestack$pose, pConsumer, 0, pMaxY, pX3, pZ3, pX0, pZ0, pMinU, pMaxU, pMinV, pMaxV, light1,
			light2);
		renderQuad(matrix4f, posestack$pose, pConsumer, 0, pMaxY, pX1, pZ1, pX2, pZ2, pMinU + uO, pMaxU + uO, pMinV, pMaxV,
			light1, light2);
		renderQuad(matrix4f, posestack$pose, pConsumer, 0, pMaxY, pX2, pZ2, pX1, pZ1, pMinU + uO, pMaxU + uO, pMinV, pMaxV,
			light1, light2);
	}

	private static void renderQuad(Matrix4f pPose, PoseStack.Pose pNormal, VertexConsumer pConsumer, float pMinY, float pMaxY,
		float pMinX, float pMinZ, float pMaxX, float pMaxZ, float pMinU, float pMaxU, float pMinV, float pMaxV,
		int light1, int light2) {
		addVertex(pPose, pNormal, pConsumer, pMaxY, pMinX, pMinZ, pMaxU, pMinV, light2);
		addVertex(pPose, pNormal, pConsumer, pMinY, pMinX, pMinZ, pMaxU, pMaxV, light1);
		addVertex(pPose, pNormal, pConsumer, pMinY, pMaxX, pMaxZ, pMinU, pMaxV, light1);
		addVertex(pPose, pNormal, pConsumer, pMaxY, pMaxX, pMaxZ, pMinU, pMinV, light2);
	}

	private static void addVertex(Matrix4f pPose, PoseStack.Pose pNormal, VertexConsumer pConsumer, float pY, float pX,
		float pZ, float pU, float pV, int light) {
		pConsumer.addVertex(pPose, pX, pY, pZ)
			.setColor(1.0f, 1.0f, 1.0f, 1.0f)
			.setUv(pU, pV)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(pNormal, 0.0F, 1.0F, 0.0F);
	}

	@Override
	public int getViewDistance() {
		return 256;
	}

	/**
	 * Case A: the old override already answered a constant.
	 *
	 * The chains run all the way to the neighbouring conveyor, far past this block.
	 */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	protected SuperByteBuffer getRotatedModel(State state) {
		return CachedBuffers.partial(AllPartialModels.CHAIN_CONVEYOR_SHAFT, state.renderedBlockState);
	}

	@Override
	protected RenderType getRenderType(ChainConveyorBlockEntity be, BlockState state) {
		return net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
	}

}
