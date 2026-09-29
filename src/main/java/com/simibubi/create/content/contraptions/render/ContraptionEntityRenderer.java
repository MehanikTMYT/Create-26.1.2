package com.simibubi.create.content.contraptions.render;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.tuple.Pair;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ClientContraption.RenderedBlocks;
import com.simibubi.create.foundation.render.BlockEntityRenderHelper;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.client.render.ShadedBlockSbbBuilder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import com.simibubi.create.foundation.model.BlockModelLayers;

public class ContraptionEntityRenderer<C extends AbstractContraptionEntity>
	extends EntityRenderer<C, ContraptionEntityRenderer.State> {
	public static final SuperByteBufferCache.Compartment<Pair<Contraption, ChunkSectionLayer>> CONTRAPTION = new SuperByteBufferCache.Compartment<>();
	private static final ThreadLocal<ThreadLocalObjects> THREAD_LOCAL_OBJECTS = ThreadLocal.withInitial(ThreadLocalObjects::new);

	public ContraptionEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static SuperByteBuffer getBuffer(Contraption contraption, VirtualRenderWorld renderWorld, ChunkSectionLayer layer) {
		return SuperByteBufferCache.getInstance().get(CONTRAPTION, Pair.of(contraption, layer), () -> buildStructureBuffer(contraption, renderWorld, layer));
	}

	/** {@code renderType} for a {@link ChunkSectionLayer} of moving (contraption-mounted) blocks. */
	public static RenderType movingBlockRenderType(ChunkSectionLayer layer) {
		return switch (layer) {
			case SOLID -> RenderTypes.solidMovingBlock();
			case CUTOUT -> RenderTypes.cutoutMovingBlock();
			case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
		};
	}

	/**
	 * Same shape as {@code SchematicRenderer.drawLayer}: tessellate every block once per layer and let
	 * each quad say which layer it belongs to, via {@link ContraptionRenderView} - the same
	 * {@code BlockAndTintGetter} wrapper that renderer needs, because {@link VirtualRenderWorld} isn't
	 * one either. Older per-block {@code model.getRenderTypes(...)} pre-filtering is gone in 26.1 along
	 * with {@code BlockRenderDispatcher}; the quad's own {@code MaterialInfo.layer()} is what 26.1
	 * uses to answer "which layer", so that's what this filters on instead.
	 */
	private static SuperByteBuffer buildStructureBuffer(Contraption contraption, VirtualRenderWorld renderWorld, ChunkSectionLayer layer) {
		ThreadLocalObjects objects = THREAD_LOCAL_OBJECTS.get();
		ModelBlockRenderer renderer = objects.modelRenderer;
		ContraptionRenderView renderView = new ContraptionRenderView(renderWorld);

		var clientContraption = contraption.getOrCreateClientContraptionLazy();
		RenderedBlocks blocks = clientContraption.getRenderedBlocks();

		ShadedBlockSbbBuilder sbbBuilder = objects.sbbBuilder;
		sbbBuilder.begin();

		BlockQuadOutput output = (x, y, z, quad, instance) -> {
			if (quad.materialInfo()
				.layer() == layer)
				sbbBuilder.putBlockBakedQuad(x, y, z, quad, instance);
		};

		BlockModelLighter.enableCaching();
		for (BlockPos pos : blocks.positions()) {
			BlockState state = blocks.lookup().apply(pos);
			if (state.getRenderShape() == RenderShape.MODEL) {
				BlockStateModel model = BlockModelLayers.modelOf(state);
				renderer.tesselateBlock(output, pos.getX(), pos.getY(), pos.getZ(), renderView, pos, state, model, state.getSeed(pos));
			}
		}
		BlockModelLighter.clearCache();

		return sbbBuilder.end();
	}

	// Not @Override: 26.1's EntityRenderer no longer has a getTextureLocation hook at all - texture
	// resolution moved elsewhere. Left as a plain, unused method rather than deleted; that belongs to
	// whoever opens the texture/model-resolution vertical, not this one.
	public Identifier getTextureLocation(C entity) {
		return null;
	}

	@Override
	public boolean shouldRender(C entity, Frustum frustum, double cameraX, double cameraY,
		double cameraZ) {
		if (entity.getContraption() == null)
			return false;
		if (!entity.isAliveOrStale())
			return false;
		if (!entity.isReadyForRender())
			return false;

		return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	/**
	 * Everything the submit half needs, read while the entity and its contraption were still in reach.
	 *
	 * <p>{@code contraption} and {@code renderWorld} are handed out rather than copied: both are the
	 * stable objects the entity already owns for as long as it is mounted, the same assumption the
	 * structure-buffer cache below already made when this was one immediate-mode method. What changes
	 * per frame - the local transform, which block entities are due to draw and with what light, which
	 * actors have something to draw - is captured as values.
	 */
	public static class State extends EntityRenderState {
		public Contraption contraption;
		public VirtualRenderWorld renderWorld;
		public Level level;
		public boolean supportsVisualization;

		/** The contraption's own rotation/anchor, frozen at extraction. Never pushed onto twice. */
		public PoseStack model;
		/** Entity position only, no local rotation - what the structure buffer's {@code renderInto} wants. */
		public Matrix4f worldTransform;
		/** {@code worldTransform} combined with {@code model} - what light sampling wants. */
		public Matrix4f lightTransform;

		public List<BlockEntityRenderState> blockEntityStates = List.of();
		public List<ActorSubmission> actorStates = List.of();
		/** Populated only by subclasses that carry bogeys (carriages); empty otherwise. */
		public List<BogeySubmission> bogeySubmissions = List.of();
	}

	/** One actor with something to draw, paired with the behaviour that will draw it. */
	private record ActorSubmission(MovementBehaviour behaviour, ActorRenderState actorState) {}

	/**
	 * One bogey with something to draw: its style/size/data resolved and its local transform already
	 * baked in, the way {@link ActorRenderState} bakes an actor's. Public because the only producer,
	 * {@code CarriageContraptionEntityRenderer}, lives in a different package.
	 */
	public record BogeySubmission(com.simibubi.create.content.trains.bogey.BogeyStyle style,
		com.simibubi.create.content.trains.bogey.BogeySizes.BogeySize size, net.minecraft.nbt.CompoundTag bogeyData,
		float wheelAngle, PoseStack.Pose transform, int lightCoords) {}

	@Override
	public void extractRenderState(C entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);

		Contraption contraption = entity.getContraption();
		state.contraption = contraption;
		if (contraption == null)
			return;

		Level level = entity.level();
		ClientContraption clientContraption = contraption.getOrCreateClientContraptionLazy();
		VirtualRenderWorld renderWorld = clientContraption.getRenderLevel();
		state.level = level;
		state.renderWorld = renderWorld;
		state.supportsVisualization = VisualizationManager.supportsVisualization(level);

		PoseStack model = new PoseStack();
		entity.applyLocalTransforms(model, partialTicks);
		state.model = model;

		Matrix4f world = new Matrix4f();
		ContraptionMatrices.translateToEntity(world, entity, partialTicks);
		state.worldTransform = world;

		Matrix4f light = new Matrix4f(world).mul(model.last()
			.pose());
		state.lightTransform = light;

		ContraptionRenderFrame frame = new ContraptionRenderFrame(model.last()
			.copy(), renderWorld, light, partialTicks);

		var adjustRenderedBlockEntities = clientContraption.getAndAdjustShouldRenderBlockEntities();
		clientContraption.scratchErroredBlockEntities.clear();
		state.blockEntityStates = BlockEntityRenderHelper.extractBlockEntities(
			clientContraption.renderedBlockEntityView, adjustRenderedBlockEntities,
			clientContraption.scratchErroredBlockEntities, renderWorld, level, light, partialTicks);
		clientContraption.shouldRenderBlockEntities.andNot(clientContraption.scratchErroredBlockEntities);

		state.actorStates = extractActors(contraption, renderWorld, level, frame);
	}

	private static List<ActorSubmission> extractActors(Contraption c, VirtualRenderWorld renderWorld, Level level,
		ContraptionRenderFrame frame) {
		List<ActorSubmission> actorStates = new ArrayList<>();

		for (Pair<StructureTemplate.StructureBlockInfo, MovementContext> actor : c.getActors()) {
			MovementContext context = actor.getRight();
			if (context == null)
				continue;
			if (context.world == null)
				context.world = level;
			StructureTemplate.StructureBlockInfo blockInfo = actor.getLeft();

			MovementBehaviour movementBehaviour = MovementBehaviour.REGISTRY.get(blockInfo.state());
			if (movementBehaviour == null)
				continue;
			if (c.isHiddenInPortal(blockInfo.pos()))
				continue;

			ActorRenderState actorState = movementBehaviour.extractRenderState(context, renderWorld,
				frame.at(blockInfo.pos()));
			if (actorState != null)
				actorStates.add(new ActorSubmission(movementBehaviour, actorState));
		}

		return actorStates;
	}

	@Override
	public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, ms, collector, camera);

		Contraption contraption = state.contraption;
		if (contraption == null)
			return;

		if (!state.supportsVisualization) {
			for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
				SuperByteBuffer sbb = getBuffer(contraption, state.renderWorld, layer);
				if (sbb.isEmpty())
					continue;
				sbb.transform(state.model)
					.useLevelLight(state.level, state.worldTransform);
				SuperBufferSubmit.submit(collector, ms, movingBlockRenderType(layer), sbb);
			}
		}

		ms.pushPose();
		ContraptionMatrices.transform(ms, state.model);
		BlockEntityRenderHelper.submitBlockEntities(state.blockEntityStates, ms, collector, camera);
		ms.popPose();

		for (ActorSubmission actor : state.actorStates)
			actor.behaviour()
				.submitInContraption(actor.actorState(), ms, collector);

		// Flywheel already drew these (CarriageContraptionVisual); this is the non-Flywheel fallback only.
		if (!state.supportsVisualization) {
			for (BogeySubmission bogey : state.bogeySubmissions) {
				ms.pushPose();
				ms.last()
					.pose()
					.mul(bogey.transform()
						.pose());
				ms.last()
					.normal()
					.mul(bogey.transform()
						.normal());
				bogey.style()
					.render(bogey.size(), state.partialTick, ms, collector, bogey.lightCoords(), OverlayTexture.NO_OVERLAY,
						bogey.wheelAngle(), bogey.bogeyData(), true);
				ms.popPose();
			}
		}
	}

	private static class ThreadLocalObjects {
		public final ModelBlockRenderer modelRenderer = new ModelBlockRenderer(
			Minecraft.getInstance().options.ambientOcclusion()
				.get(),
			true, Minecraft.getInstance()
				.getBlockColors());
		public final ShadedBlockSbbBuilder sbbBuilder = ShadedBlockSbbBuilder.create();
	}
}
