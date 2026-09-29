package com.simibubi.create.foundation.render;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import com.simibubi.create.infrastructure.config.AllConfigs;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import net.createmod.catnip.api.registry.RegisteredObjectsHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BlockEntityRenderHelper {

	/**
	 * The extraction half of the contraption/schematic block-entity loop below, for callers on 26.1.2's
	 * split pipeline.
	 *
	 * <p>Deliberately not {@link BlockEntityRenderDispatcher#tryExtractRenderState}: that helper also
	 * gates on distance-to-camera via {@code shouldRender(blockEntity, cameraPos)}, comparing the
	 * dispatcher's real camera position against {@code blockEntity.getBlockPos()} - which, for a block
	 * entity mounted on a contraption, is a position local to the structure, not world space. Reusing
	 * that gate here would cull block entities by a distance that has nothing to do with how far they
	 * actually are from the camera. The loop below is what {@code tryExtractRenderState} does minus that
	 * one check, which is exactly what the immediate-mode version above never had either.
	 */
	public static List<BlockEntityRenderState> extractBlockEntities(List<BlockEntity> blockEntities,
		BitSet shouldRenderBEs, BitSet erroredBEsOut, @Nullable VirtualRenderWorld renderLevel, Level realLevel,
		@Nullable Matrix4f lightTransform, float pt) {
		List<BlockEntityRenderState> states = new ArrayList<>(shouldRenderBEs.cardinality());
		BlockEntityRenderDispatcher dispatcher = Minecraft.getInstance()
			.getBlockEntityRenderDispatcher();

		for (int i = shouldRenderBEs.nextSetBit(0); i >= 0 && i < blockEntities.size(); i = shouldRenderBEs.nextSetBit(i + 1)) {
			BlockEntity blockEntity = blockEntities.get(i);
			if (VisualizationManager.supportsVisualization(realLevel) && VisualizationHelper.skipVanillaRender(blockEntity))
				continue;

			BlockEntityRenderer<BlockEntity, BlockEntityRenderState> renderer = dispatcher.getRenderer(blockEntity);
			if (renderer == null) {
				// Don't bother looping over it again if we can't do anything with it.
				erroredBEsOut.set(i);
				continue;
			}
			if (!blockEntity.hasLevel() || !blockEntity.getType()
				.isValid(blockEntity.getBlockState()))
				continue;

			try {
				BlockPos pos = blockEntity.getBlockPos();
				int realLevelLight = LevelRenderer.getLightCoords(realLevel, getLightPos(lightTransform, pos));
				if (renderLevel != null)
					renderLevel.setExternalLight(realLevelLight);

				BlockEntityRenderState state = renderer.createRenderState();
				// No real camera position: the block entity's own position is local to the contraption,
				// and this loop never had a world-space camera position to hand renderers before either.
				renderer.extractRenderState(blockEntity, state, pt, net.minecraft.world.phys.Vec3.ZERO, null);
				states.add(state);
			} catch (Exception e) {
				erroredBEsOut.set(i);

				String message = "BlockEntity " + RegisteredObjectsHelper.getKeyOrThrow(blockEntity.getType()) + " could not be rendered virtually.";
				if (AllConfigs.client().explainRenderErrors.get()) Create.LOGGER.error(message, e);
				else Create.LOGGER.error(message);
			}
		}

		if (renderLevel != null)
			renderLevel.resetExternalLight();

		return states;
	}

	/** The submit half. No block-entity reads here - only what {@link #extractBlockEntities} captured. */
	public static void submitBlockEntities(List<BlockEntityRenderState> states, PoseStack ms,
		SubmitNodeCollector collector, CameraRenderState camera) {
		BlockEntityRenderDispatcher dispatcher = Minecraft.getInstance()
			.getBlockEntityRenderDispatcher();

		for (BlockEntityRenderState state : states) {
			ms.pushPose();
			TransformStack.of(ms)
				.translate(state.blockPos);
			dispatcher.submit(state, ms, collector, camera);
			ms.popPose();
		}
	}
	/**
	 * Renders the given list of BlockEntities, skipping those not marked in shouldRenderBEs,
	 * and marking those that error in erroredBEsOut.
	 *
	 * @param blockEntities   The list of BlockEntities to render.
	 * @param shouldRenderBEs A BitSet marking which BlockEntities in the list should be rendered. This will not be modified.
	 * @param erroredBEsOut   A BitSet to mark BlockEntities that error during rendering. This will be modified.
	 */
	public static void renderBlockEntities(List<BlockEntity> blockEntities, BitSet shouldRenderBEs, BitSet erroredBEsOut, @javax.annotation.Nullable VirtualRenderWorld renderLevel, Level realLevel, PoseStack ms, @javax.annotation.Nullable Matrix4f lightTransform, MultiBufferSource buffer,
										   float pt) {
		for (int i = shouldRenderBEs.nextSetBit(0); i >= 0 && i < blockEntities.size(); i = shouldRenderBEs.nextSetBit(i + 1)) {
			BlockEntity blockEntity = blockEntities.get(i);
			if (VisualizationManager.supportsVisualization(realLevel) && VisualizationHelper.skipVanillaRender(blockEntity))
				continue;

			BlockEntityRenderer<BlockEntity> renderer = Minecraft.getInstance()
				.getBlockEntityRenderDispatcher()
				.getRenderer(blockEntity);
			if (renderer == null) {
				// Don't bother looping over it again if we can't do anything with it.
				erroredBEsOut.set(i);
				continue;
			}

			BlockPos pos = blockEntity.getBlockPos();
			ms.pushPose();
			TransformStack.of(ms)
				.translate(pos);

			try {
				int realLevelLight = LevelRenderer.getLightCoords(realLevel, getLightPos(lightTransform, pos));

				int light;
				if (renderLevel != null) {
					renderLevel.setExternalLight(realLevelLight);
					light = LevelRenderer.getLightCoords(renderLevel, pos);
				} else {
					light = realLevelLight;
				}

				renderer.render(blockEntity, pt, ms, buffer, light, OverlayTexture.NO_OVERLAY);

			} catch (Exception e) {
				// Prevent this BE from causing more issues in the future.
				erroredBEsOut.set(i);

				String message = "BlockEntity " + RegisteredObjectsHelper.getKeyOrThrow(blockEntity.getType()) + " could not be rendered virtually.";
				if (AllConfigs.client().explainRenderErrors.get()) Create.LOGGER.error(message, e);
				else Create.LOGGER.error(message);
			}

			ms.popPose();
		}

		if (renderLevel != null) {
			renderLevel.resetExternalLight();
		}
	}

	private static BlockPos getLightPos(@Nullable Matrix4f lightTransform, BlockPos contraptionPos) {
		if (lightTransform != null) {
			Vector4f lightVec = new Vector4f(contraptionPos.getX() + .5f, contraptionPos.getY() + .5f, contraptionPos.getZ() + .5f, 1);
			lightVec.mul(lightTransform);
			return BlockPos.containing(lightVec.x(), lightVec.y(), lightVec.z());
		} else {
			return contraptionPos;
		}
	}

}
