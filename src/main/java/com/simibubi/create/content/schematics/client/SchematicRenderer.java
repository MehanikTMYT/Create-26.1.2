package com.simibubi.create.content.schematics.client;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.model.BlockModelLayers;
import com.simibubi.create.foundation.render.BlockEntityRenderHelper;

import net.createmod.catnip.api.client.animation.AnimationTickHolder;
import net.createmod.catnip.api.level.wrapper.SchematicLevel;
import net.createmod.catnip.api.client.render.ShadedBlockSbbBuilder;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Bakes a whole schematic into one buffer per chunk layer.
 *
 * <p>The shape of the job is unchanged - walk the schematic's blocks, tessellate each one into a
 * {@link ShadedBlockSbbBuilder}, keep the result per layer - but every step of it moved in 26.1.
 *
 * <p>{@code BlockRenderDispatcher} is gone, so the model comes from the model set directly and the
 * renderer is constructed rather than borrowed. {@code tesselateBlock} no longer takes a pose, a
 * layer, or model data: it takes the block's position as three floats, and emits every quad of the
 * block to a {@link BlockQuadOutput}, each quad already carrying the layer it belongs to. So the
 * per-layer filter that used to be an argument is now the output itself, and the per-block
 * {@code getRenderTypes} pre-check has nothing left to check - a quad names its own layer.
 *
 * <p>Model data travels the same way it does for any other 26.1 model: the model asks the level for
 * it during {@code collectParts}, rather than the caller looking it up and passing it in.
 */
public class SchematicRenderer {

	private static final ThreadLocal<ThreadLocalObjects> THREAD_LOCAL_OBJECTS = ThreadLocal.withInitial(ThreadLocalObjects::new);

	private final Map<ChunkSectionLayer, SuperByteBuffer> bufferCache = new EnumMap<>(ChunkSectionLayer.class);
	private boolean changed;
	protected final SchematicLevel schematic;
	private final BlockPos anchor;
	private final List<BlockEntity> renderedBlockEntities = new ArrayList<>();
	private final BitSet shouldRenderBlockEntities = new BitSet();
	private final BitSet scratchErroredBlockEntities = new BitSet();

	public SchematicRenderer(SchematicLevel world) {
		this.anchor = world.anchor;
		this.schematic = world;
		this.changed = true;

		for (var renderedBlockEntity : schematic.getRenderedBlockEntities()) {
			renderedBlockEntities.add(renderedBlockEntity);
		}
		shouldRenderBlockEntities.set(0, renderedBlockEntities.size());
	}

	public void update() {
		changed = true;
	}

	public void render(PoseStack ms, SuperRenderTypeBuffer buffers) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null)
			return;
		if (changed)
			redraw();
		changed = false;

		bufferCache.forEach((layer, buffer) -> {
			buffer.renderInto(ms, buffers.getBuffer(layer));
		});
		scratchErroredBlockEntities.clear();
		BlockEntityRenderHelper.renderBlockEntities(renderedBlockEntities, shouldRenderBlockEntities, scratchErroredBlockEntities, null, schematic, ms, null, buffers, AnimationTickHolder.getPartialTicks());

		// Don't bother looping over errored BEs again.
		shouldRenderBlockEntities.andNot(scratchErroredBlockEntities);
	}

	protected void redraw() {
		bufferCache.clear();

		for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
			SuperByteBuffer buffer = drawLayer(layer);
			if (!buffer.isEmpty())
				bufferCache.put(layer, buffer);
		}
	}

	protected SuperByteBuffer drawLayer(ChunkSectionLayer layer) {
		Minecraft mc = Minecraft.getInstance();
		ModelBlockRenderer renderer = new ModelBlockRenderer(mc.options.ambientOcclusion()
			.get(), true, mc.getBlockColors());
		ThreadLocalObjects objects = THREAD_LOCAL_OBJECTS.get();

		BlockPos.MutableBlockPos mutableBlockPos = objects.mutableBlockPos;
		SchematicLevel renderWorld = schematic;
		SchematicRenderView renderView = new SchematicRenderView(renderWorld);
		BoundingBox bounds = renderWorld.getBounds();

		ShadedBlockSbbBuilder sbbBuilder = objects.sbbBuilder;
		sbbBuilder.begin();

		// One layer is being built, so every quad belonging to another is dropped here. This is the
		// same selection the old layer argument made inside tesselateBlock, moved to where the layer
		// is now known: on the quad.
		BlockQuadOutput output = (x, y, z, quad, instance) -> {
			if (quad.materialInfo()
				.layer() == layer)
				sbbBuilder.putBlockBakedQuad(x, y, z, quad, instance);
		};

		renderWorld.renderMode = true;
		BlockModelLighter.enableCaching();
		for (BlockPos localPos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
			BlockPos pos = mutableBlockPos.setWithOffset(localPos, anchor);
			BlockState state = renderWorld.getBlockState(pos);

			if (state.getRenderShape() == RenderShape.MODEL) {
				BlockStateModel model = BlockModelLayers.modelOf(state);
				renderer.tesselateBlock(output, localPos.getX(), localPos.getY(), localPos.getZ(), renderView, pos,
					state, model, state.getSeed(pos));
			}
		}
		BlockModelLighter.clearCache();
		renderWorld.renderMode = false;

		return sbbBuilder.end();
	}

	private static class ThreadLocalObjects {
		public final BlockPos.MutableBlockPos mutableBlockPos = new BlockPos.MutableBlockPos();
		public final ShadedBlockSbbBuilder sbbBuilder = ShadedBlockSbbBuilder.create();
	}

}
