package com.simibubi.create.content.kinetics.base;

import com.simibubi.create.foundation.model.BlockModelLayers;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.KineticDebugger;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import com.simibubi.create.foundation.animation.AnimationTime;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Base for the renderers of blocks that visibly spin.
 *
 * The rotation maths is deliberately kept here and nowhere else: subclasses say which model to spin and
 * about which state, and the angle, tint and render pass are worked out once, in
 * {@link #extractKineticRotation}. A subclass that needed its own copy of the angle formula would drift
 * from the rest of the network the moment either side changed.
 */
public abstract class KineticBlockEntityRenderer<T extends KineticBlockEntity, S extends KineticBlockEntityRenderState>
	extends SafeBlockEntityRenderer<T, S> {

	public static final SuperByteBufferCache.Compartment<BlockState> KINETIC_BLOCK =
		new SuperByteBufferCache.Compartment<>();
	public static boolean rainbowMode = false;

	public KineticBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	/**
	 * The plain spinning block, for the many kinetic blocks that need nothing beyond it.
	 *
	 * The generic base cannot build its own state - it does not know which subclass of
	 * {@link KineticBlockEntityRenderState} a subclass wants - so every concrete renderer says so itself,
	 * and forgetting to is a compile error rather than a cast failure mid-frame.
	 */
	public static class Plain extends KineticBlockEntityRenderer<KineticBlockEntity, KineticBlockEntityRenderState> {

		public Plain(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public KineticBlockEntityRenderState createRenderState() {
			return new KineticBlockEntityRenderState();
		}
	}

	@Override
	protected void extractSafe(T be, S state, float partialTicks, Vec3 cameraPosition) {
		state.visualized = VisualizationManager.supportsVisualization(be.getLevel());
		if (state.visualized)
			return;

		state.renderedBlockState = getRenderedBlockState(be);
		state.renderType = getRenderType(be, state.renderedBlockState);
		extractKineticRotation(be, state);
	}

	@Override
	protected void submitSafe(S state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.visualized)
			return;

		SuperByteBuffer buffer = getRotatedModel(state);
		SuperBufferSubmit.submit(collector, ms, state.renderType,
			kineticRotationTransform(buffer, state, state.lightCoords));
	}

	protected BlockState getRenderedBlockState(T be) {
		return be.getBlockState();
	}

	/**
	 * Which pass to draw the spinning model in.
	 *
	 * <p>The old code asked the baked model for the set of chunk layers it used and took the
	 * frontmost. 26.1 removed that set and put the layer on each quad, so {@link BlockModelLayers}
	 * walks the quads and performs the same reduction - the strictest layer present wins, with the
	 * same {@code 42L} variant seed and the same cutout fallback for a model with no quads.
	 *
	 * <p>Between Round 54 and Round 58 this asked only whether any part of the model was translucent
	 * and sent everything else to cutout, because that is the one question a whole model can still
	 * answer for itself. The solid pass is reachable again now that the layer is read per quad.
	 */
	protected RenderType getRenderType(T be, BlockState state) {
		Level level = be.getLevel();
		BlockPos pos = be.getBlockPos();
		BlockStateModel model = BlockModelLayers.modelOf(state);
		ChunkSectionLayer layer = level instanceof BlockAndTintGetter tinted
			? BlockModelLayers.of(model, tinted, pos, state)
			: BlockModelLayers.of(model);
		return switch (layer) {
			case SOLID -> RenderTypes.solidMovingBlock();
			case CUTOUT -> RenderTypes.cutoutMovingBlock();
			case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
		};
	}

	/**
	 * The model to spin. Reads only the render state, because it runs during submission.
	 */
	protected SuperByteBuffer getRotatedModel(S state) {
		return CachedBuffers.block(KINETIC_BLOCK, state.renderedBlockState);
	}

	/** Works out this frame's angle, axis and tint from the block entity. Extraction only. */
	public static void extractKineticRotation(KineticBlockEntity be, KineticBlockEntityRenderState state) {
		Direction.Axis axis = getRotationAxisOf(be);
		state.rotationAxis = axis;
		state.angle = getAngleForBe(be, be.getBlockPos(), axis);
		state.color = getKineticColor(be);
	}

	/**
	 * The tint a kinetic block carries: its network's debug colour, a stress warning, or plain white.
	 */
	public static Color getKineticColor(KineticBlockEntity be) {
		if (KineticDebugger.isActive()) {
			rainbowMode = true;
			return be.hasNetwork() ? Color.generateFromLong(be.network) : Color.WHITE;
		}

		float overStressedEffect = be.effects.overStressedEffect;
		if (overStressedEffect == 0)
			return Color.WHITE;

		boolean overstressed = overStressedEffect > 0;
		Color color = overstressed ? Color.RED : Color.SPRING_GREEN;
		float weight = overstressed ? overStressedEffect : -overStressedEffect;
		return Color.WHITE.mixWith(color, weight);
	}

	public static float getAngleForBe(KineticBlockEntity be, final BlockPos pos, Direction.Axis axis) {
		float time = AnimationTime.getRenderTime(be.getLevel());
		float offset = getRotationOffsetForPosition(be, pos, axis);
		float angle = ((time * be.getSpeed() * 3f / 10 + offset) % 360) / 180 * (float) Math.PI;
		return angle;
	}

	/** Applies the extracted rotation and tint to a buffer, about the state's own axis. */
	public static SuperByteBuffer standardKineticRotationTransform(SuperByteBuffer buffer,
		KineticBlockEntityRenderState state, int light) {
		return kineticRotationTransform(buffer, state, light);
	}

	/** Applies the extracted rotation and tint to a buffer. Submission only - reads nothing live. */
	public static SuperByteBuffer kineticRotationTransform(SuperByteBuffer buffer,
		KineticBlockEntityRenderState state, int light) {
		return kineticRotationTransform(buffer, state.rotationAxis, state.angle, state.color, light);
	}

	/** The same, for renderers that spin a second model about an axis of their own choosing. */
	public static SuperByteBuffer kineticRotationTransform(SuperByteBuffer buffer, Direction.Axis axis, float angle,
		Color color, int light) {
		buffer.light(light);
		buffer.rotateCentered(angle, Direction.get(AxisDirection.POSITIVE, axis));
		buffer.color(color);
		return buffer;
	}

	/** Places a spun model, the way {@link #submitSafe} does, for renderers that draw several. */
	public static void submitRotatingBuffer(KineticBlockEntityRenderState state, SuperByteBuffer buffer, PoseStack ms,
		SubmitNodeCollector collector, int light) {
		SuperBufferSubmit.submit(collector, ms, state.renderType,
			kineticRotationTransform(buffer, state, light));
	}

	/** Places the standard kinetic block model, spun. */
	public static void submitRotatingKineticBlock(KineticBlockEntityRenderState state, BlockState renderedState,
		PoseStack ms, SubmitNodeCollector collector, int light) {
		submitRotatingBuffer(state, CachedBuffers.block(KINETIC_BLOCK, renderedState), ms, collector, light);
	}

	public static float getRotationOffsetForPosition(KineticBlockEntity be, final BlockPos pos,
		final Direction.Axis axis) {
		return KineticBlockEntityVisual.rotationOffset(be.getBlockState(), axis, pos) + be.getRotationAngleOffset(axis);
	}

	public static BlockState shaft(Direction.Axis axis) {
		return AllBlocks.SHAFT.getDefaultState()
			.setValue(BlockStateProperties.AXIS, axis);
	}

	public static Direction.Axis getRotationAxisOf(KineticBlockEntity be) {
		return ((IRotate) be.getBlockState()
			.getBlock()).getRotationAxis(be.getBlockState());
	}

}
