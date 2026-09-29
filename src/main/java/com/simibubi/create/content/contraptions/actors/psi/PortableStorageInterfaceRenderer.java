package com.simibubi.create.content.contraptions.actors.psi;

import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorRenderState;
import com.simibubi.create.content.contraptions.render.ContraptionRenderFrame;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.animation.LerpedFloat;
import net.createmod.catnip.api.math.AngleHelper;
import net.createmod.catnip.api.nbt.NBTHelper;
import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public class PortableStorageInterfaceRenderer
	extends SafeBlockEntityRenderer<PortableStorageInterfaceBlockEntity, PortableStorageInterfaceRenderer.State> {

	/** How far the interface has extended, and whether it is lit. */
	public static class State extends com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState {
		public boolean draw;
		public boolean connected;
		public float progress;
	}

	@Override
	public State createRenderState() {
		return new State();
	}


	public PortableStorageInterfaceRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	protected void extractSafe(PortableStorageInterfaceBlockEntity be, State state, float partialTicks,
		net.minecraft.world.phys.Vec3 cameraPosition) {
		state.draw = !VisualizationManager.supportsVisualization(be.getLevel());
		if (!state.draw)
			return;

		state.connected = be.isConnected();
		state.progress = be.getExtensionDistance(partialTicks);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms,
		net.minecraft.client.renderer.SubmitNodeCollector collector,
		net.minecraft.client.renderer.state.level.CameraRenderState camera) {
		if (!state.draw)
			return;

		render(state.blockState, state.connected, state.progress, null, sbb -> {
			sbb.light(state.lightCoords);
			com.simibubi.create.foundation.render.SuperBufferSubmit.submit(collector, ms,
				RenderTypes.solidMovingBlock(), sbb);
		});
	}

	/**
	 * The portable interface as it is mounted on a contraption.
	 *
	 * <p>{@code PortableStorageInterfaceMovement.getAnimation(context)} returns a {@link LerpedFloat}
	 * the contraption keeps chasing, so both the interpolated extension and whether it has settled are
	 * read here. Carrying the {@code LerpedFloat} itself would sample it again, at a different value,
	 * against a partial tick that no longer matches.
	 */
	public static PsiActorState extractInContraption(MovementContext context, VirtualRenderWorld renderWorld,
		ContraptionRenderFrame frame) {
		PsiActorState state = new PsiActorState();
		state.frame = frame;
		state.blockState = context.state;
		state.lightCoords = LevelRenderer.getLightCoords(renderWorld, context.localPos);

		LerpedFloat animation = PortableStorageInterfaceMovement.getAnimation(context);
		state.progress = animation.getValue(frame.partialTicks());
		state.lit = animation.settled();
		return state;
	}

	public static void submitInContraption(PsiActorState state, PoseStack ms, SubmitNodeCollector collector) {
		render(state.blockState, state.lit, state.progress, state.frame.toPoseStack(), sbb -> {
			sbb.light(state.lightCoords)
				.useLevelLight(state.frame.levelLight(), state.frame.lightTransform());
			SuperBufferSubmit.submit(collector, ms, RenderTypes.solidMovingBlock(), sbb);
		});
	}

	/** @see #extractInContraption */
	public static class PsiActorState extends ActorRenderState {
		public float progress;
		public boolean lit;
	}

	private static void render(BlockState blockState, boolean lit, float progress, PoseStack local,
		Consumer<SuperByteBuffer> drawCallback) {
		// Deferred-safe buffers: this helper is shared by the block-entity path and the contraption
		// path, and both of them now submit rather than draw.
		SuperByteBuffer middle = CachedBuffers.deferredPartial(getMiddleForState(blockState, lit), blockState);
		SuperByteBuffer top = CachedBuffers.deferredPartial(getTopForState(blockState), blockState);

		if (local != null) {
			middle.transform(local);
			top.transform(local);
		}
		Direction facing = blockState.getValue(PortableStorageInterfaceBlock.FACING);
		rotateToFacing(middle, facing);
		rotateToFacing(top, facing);
		middle.translate(0, progress * 0.5f + 0.375f, 0);
		top.translate(0, progress, 0);

		drawCallback.accept(middle);
		drawCallback.accept(top);
	}

	private static void rotateToFacing(SuperByteBuffer buffer, Direction facing) {
		buffer.center()
			.rotateYDegrees(AngleHelper.horizontalAngle(facing))
			.rotateXDegrees(facing == Direction.UP ? 0 : facing == Direction.DOWN ? 180 : 90)
			.uncenter();
	}

	static PortableStorageInterfaceBlockEntity getTargetPSI(MovementContext context) {
		String _workingPos_ = PortableStorageInterfaceMovement._workingPos_;
		if (!context.data.contains(_workingPos_))
			return null;

		BlockPos pos = NBTHelper.readBlockPos(context.data, _workingPos_);
		BlockEntity blockEntity = context.world.getBlockEntity(pos);
		if (!(blockEntity instanceof PortableStorageInterfaceBlockEntity psi))
			return null;

		if (!psi.isTransferring())
			return null;
		return psi;
	}

	static PartialModel getMiddleForState(BlockState state, boolean lit) {
		if (AllBlocks.PORTABLE_FLUID_INTERFACE.has(state))
			return lit ? AllPartialModels.PORTABLE_FLUID_INTERFACE_MIDDLE_POWERED
				: AllPartialModels.PORTABLE_FLUID_INTERFACE_MIDDLE;
		return lit ? AllPartialModels.PORTABLE_STORAGE_INTERFACE_MIDDLE_POWERED
			: AllPartialModels.PORTABLE_STORAGE_INTERFACE_MIDDLE;
	}

	static PartialModel getTopForState(BlockState state) {
		if (AllBlocks.PORTABLE_FLUID_INTERFACE.has(state))
			return AllPartialModels.PORTABLE_FLUID_INTERFACE_TOP;
		return AllPartialModels.PORTABLE_STORAGE_INTERFACE_TOP;
	}

}
