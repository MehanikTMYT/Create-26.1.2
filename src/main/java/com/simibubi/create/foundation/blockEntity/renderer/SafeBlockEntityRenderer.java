package com.simibubi.create.foundation.blockEntity.renderer;

import org.jetbrains.annotations.NotNull;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.CachedRenderBBBlockEntity;
import com.simibubi.create.foundation.mixin.accessor.LevelRendererAccessor;

import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The base every Create block-entity renderer sits on, moved onto the 26.1.2 contract.
 *
 * 26.1.2 split rendering in two: {@code extractRenderState} may read the block entity, {@code submit}
 * may not - it receives the state object and nothing else. This class keeps the shape its subclasses
 * already had, split along that seam:
 *
 * <pre>
 *   renderSafe(be, partialTicks, ms, bufferSource, light, overlay)
 *       ↓
 *   extractSafe(be, state, partialTicks, cameraPosition)     reads the block entity
 *   submitSafe(state, ms, collector, camera)                 draws from the state
 * </pre>
 *
 * The validity guard moved with it. It used to run at the top of every render; it now runs once during
 * extraction and travels as {@link CreateBlockEntityRenderState#valid}. Both entry points are final so
 * a subclass cannot accidentally reintroduce the old single-phase shape by overriding the wrong one.
 */
public abstract class SafeBlockEntityRenderer<T extends BlockEntity, S extends CreateBlockEntityRenderState>
	implements BlockEntityRenderer<T, S> {

	@Override
	public final void extractRenderState(T be, S state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);

		state.valid = !isInvalid(be);
		state.partialTicks = partialTicks;
		if (!state.valid)
			return;

		state.blockState = be.getBlockState();
		extractSafe(be, state, partialTicks, cameraPosition);
	}

	/** Copies out of the block entity everything {@link #submitSafe} will need. */
	protected abstract void extractSafe(T be, S state, float partialTicks, Vec3 cameraPosition);

	@Override
	public final void submit(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.valid)
			return;
		submitSafe(state, ms, collector, camera);
	}

	/** Emits draw calls. The block entity is deliberately out of reach here. */
	protected abstract void submitSafe(S state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera);

	public boolean isInvalid(T be) {
		return !be.hasLevel() || be.getBlockState()
			.getBlock() == Blocks.AIR;
	}

	/**
	 * Frustum test for loose items a renderer draws near the block.
	 *
	 * Still takes a level because the Ponder exemption depends on it, and still belongs to extraction:
	 * it reads the live frustum, which is a property of the frame being prepared.
	 */
	public boolean shouldCullItem(Vec3 itemPos, Level level) {
		if (level instanceof PonderLevel)
			return false;

		LevelRendererAccessor accessor = (LevelRendererAccessor) Minecraft.getInstance().levelRenderer;
		Frustum frustum = accessor.create$getCapturedFrustum() != null ?
			accessor.create$getCapturedFrustum() :
			accessor.create$getCullingFrustum();

		AABB itemBB = new AABB(
				itemPos.x - 0.25,
				itemPos.y - 0.25,
				itemPos.z - 0.25,
				itemPos.x + 0.25,
				itemPos.y + 0.25,
				itemPos.z + 0.25
		);

		return !frustum.isVisible(itemBB);
	}

	@Override
	public @NotNull AABB getRenderBoundingBox(@NotNull T blockEntity) {
		if (blockEntity instanceof CachedRenderBBBlockEntity cbe)
			return cbe.getRenderBoundingBox();

		return BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
	}
}
