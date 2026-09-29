package com.simibubi.create.foundation.render;

import java.util.function.BiFunction;
import java.util.function.Function;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.simibubi.create.Create;

import net.createmod.catnip.api.client.gui.texture.CatnipSpecialTextures;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/**
 * Create's own render types.
 *
 * <p>Until 26.1 each of these was a {@code RenderType.CompositeState} assembled from
 * {@code RenderStateShard} singletons, and the GPU state they described was applied by callbacks
 * around the draw. 26.1 moved the immutable half of that state - shader, vertex format, blend,
 * depth, cull, write masks - into a {@link RenderPipeline} that is registered once, and left the
 * per-draw half - which textures to bind, whether to sort, buffer size, outline and crumbling - on
 * a {@link RenderSetup}. Nothing here recreates a shard or a composite state; every old property is
 * carried over to whichever of the two owners now holds it.
 *
 * <p>The shard-to-owner map used throughout:
 *
 * <pre>
 *   setShaderState        -> the pipeline's vertex/fragment shader and defines
 *   setTextureState       -> RenderSetup#withTexture, with blur/mipmap now a GpuSampler
 *   setTransparencyState  -> pipeline ColorTargetState(BlendFunction)
 *   setCullState          -> pipeline withCull
 *   setWriteMaskState     -> pipeline ColorTargetState write mask / DepthStencilState
 *   setLightmapState      -> RenderSetup#useLightmap
 *   setOverlayState       -> RenderSetup#useOverlay
 *   createCompositeState  -> RenderSetup#setOutline
 *   create(.., affectsCrumbling, sortOnUpload, ..) -> RenderSetup#affectsCrumbling / #sortOnUpload
 * </pre>
 */
public class RenderTypes {

	/** Matches the old {@code BLOCK_SHEET}: the atlas as it filters itself, nearest and unmipped. */
	private static GpuSampler blockSheet() {
		return RenderSystem.getSamplerCache()
			.getClampToEdge(FilterMode.NEAREST);
	}

	/** Matches the old {@code BLOCK_SHEET_MIPPED}: nearest filtering, mipmaps on. */
	private static GpuSampler blockSheetMipped() {
		return RenderSystem.getSamplerCache()
			.getClampToEdge(FilterMode.NEAREST, true);
	}

	// ------------------------------------------------------------------------------------------
	// Pipelines Create owns. Everything else reuses a vanilla pipeline whose state already matches.
	// ------------------------------------------------------------------------------------------

	/**
	 * Additive block geometry.
	 *
	 * <p>Old state: {@code RENDERTYPE_SOLID} shader over {@code DefaultVertexFormat.BLOCK},
	 * {@code ADDITIVE_TRANSPARENCY} and {@code NO_CULL}. The 1.21.1 solid shader for block-format
	 * geometry drawn outside the chunk renderer is {@code core/block} in 26.1, which is what
	 * {@code BLOCK_SNIPPET} carries; {@code ADDITIVE_TRANSPARENCY} was {@code blendFunc(ONE, ONE)},
	 * which is {@link BlendFunction#ADDITIVE}.
	 */
	public static final RenderPipeline ADDITIVE_PIPELINE = RenderPipeline.builder(RenderPipelines.BLOCK_SNIPPET)
		.withLocation(Create.asResource("pipeline/additive"))
		.withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
		.withCull(false)
		.build();

	/**
	 * The pass Create calls "glowing".
	 *
	 * <p>It is not emissive and it is not fullbright. The old custom {@code create:glowing_shader}
	 * was, line for line, vanilla's {@code rendertype_entity_solid} with two things removed: the
	 * damage-overlay mix in the fragment stage, and the {@code minecraft_mix_light} diffuse term in
	 * the vertex stage. It still multiplied by the lightmap. 26.1 folded every entity shader into
	 * one {@code core/entity} program selected by defines, and those two omissions are precisely
	 * {@code NO_OVERLAY} and {@code NO_CARDINAL_LIGHTING} - so the custom GLSL is no longer needed
	 * and this pipeline uses vanilla's shader.
	 *
	 * <p>The old composite listed {@code OVERLAY}, but the shader never read {@code Sampler1}. With
	 * {@code NO_OVERLAY} the program does not declare that sampler, so the setup below does not bind
	 * it - the same choice vanilla makes for its own {@code breeze_wind}.
	 */
	public static final RenderPipeline ITEM_GLOWING_SOLID_PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
		.withLocation(Create.asResource("pipeline/item_glowing_solid"))
		.withShaderDefine("NO_OVERLAY")
		.withShaderDefine("NO_CARDINAL_LIGHTING")
		.build();

	/** As {@link #ITEM_GLOWING_SOLID_PIPELINE}, with the old {@code TRANSLUCENT_TRANSPARENCY}. */
	public static final RenderPipeline ITEM_GLOWING_TRANSLUCENT_PIPELINE = RenderPipeline
		.builder(RenderPipelines.ENTITY_SNIPPET)
		.withLocation(Create.asResource("pipeline/item_glowing_translucent"))
		.withShaderDefine("NO_OVERLAY")
		.withShaderDefine("NO_CARDINAL_LIGHTING")
		.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
		.build();

	/**
	 * The train map.
	 *
	 * <p>Old state: the text shader over {@code POSITION_COLOR_TEX_LIGHTMAP} with
	 * {@code NO_TRANSPARENCY}. Vanilla's {@code TEXT} pipeline is the same program and format but
	 * blends, because {@code TEXT_SNIPPET} sets a translucent colour target; {@link
	 * ColorTargetState#DEFAULT} puts it back to opaque with a full write mask.
	 */
	public static final RenderPipeline TRAIN_MAP_PIPELINE = RenderPipeline
		.builder(RenderPipelines.TEXT_SNIPPET, RenderPipelines.FOG_SNIPPET)
		.withLocation(Create.asResource("pipeline/train_map"))
		.withVertexShader("core/rendertype_text")
		.withFragmentShader("core/rendertype_text")
		.withSampler("Sampler0")
		.withSampler("Sampler2")
		.withColorTargetState(ColorTargetState.DEFAULT)
		.build();

	// NeoForge routes by event type now: RegisterRenderPipelinesEvent is an IModBusEvent, so there
	// is no bus attribute to choose. Touching this class also forces the pipelines above to build.
	@EventBusSubscriber(value = Dist.CLIENT)
	public static class Pipelines {
		@SubscribeEvent
		public static void register(RegisterRenderPipelinesEvent event) {
			event.registerPipeline(ADDITIVE_PIPELINE);
			event.registerPipeline(ITEM_GLOWING_SOLID_PIPELINE);
			event.registerPipeline(ITEM_GLOWING_TRANSLUCENT_PIPELINE);
			event.registerPipeline(TRAIN_MAP_PIPELINE);
		}
	}

	// ------------------------------------------------------------------------------------------
	// Render types
	// ------------------------------------------------------------------------------------------

	/**
	 * Entity-lit block geometry with a mipmapped atlas. The only thing these three add over
	 * vanilla's entity sheets is the mipmapped sampler, which is why they reuse vanilla's pipelines.
	 */
	private static final RenderType ENTITY_SOLID_BLOCK_MIPPED = RenderType.create(
		createLayerName("entity_solid_block_mipped"), RenderSetup.builder(RenderPipelines.ENTITY_SOLID)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheetMipped)
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	/**
	 * The old shard was {@code RENDERTYPE_ENTITY_CUTOUT} with no cull shard, so culling was on.
	 * 26.1's {@code ENTITY_CUTOUT} disables culling and adds per-face lighting; the pipeline that
	 * actually matches is {@code ENTITY_CUTOUT_CULL}.
	 */
	private static final RenderType ENTITY_CUTOUT_BLOCK_MIPPED = RenderType.create(
		createLayerName("entity_cutout_block_mipped"), RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT_CULL)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheetMipped)
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	private static final RenderType ENTITY_TRANSLUCENT_BLOCK_MIPPED = RenderType.create(
		createLayerName("entity_translucent_block_mipped"),
		RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT_CULL)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheetMipped)
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.sortOnUpload()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	private static final RenderType ADDITIVE = RenderType.create(createLayerName("additive"),
		RenderSetup.builder(ADDITIVE_PIPELINE)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheet)
			.useLightmap()
			.useOverlay()
			.affectsCrumbling()
			.sortOnUpload()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	private static final RenderType ITEM_GLOWING_SOLID = RenderType.create(createLayerName("item_glowing_solid"),
		RenderSetup.builder(ITEM_GLOWING_SOLID_PIPELINE)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheet)
			.useLightmap()
			.affectsCrumbling()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	private static final RenderType ITEM_GLOWING_TRANSLUCENT = RenderType.create(
		createLayerName("item_glowing_translucent"), RenderSetup.builder(ITEM_GLOWING_TRANSLUCENT_PIPELINE)
			.withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, RenderTypes::blockSheet)
			.useLightmap()
			.affectsCrumbling()
			.sortOnUpload()
			.bufferSize(256)
			.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
			.createRenderSetup());

	/**
	 * Train cube particles. The old particle render type bound Catnip's blank texture and drew
	 * {@code DefaultVertexFormat.PARTICLE} quads with translucent blending and depth writes off.
	 * Vanilla's {@code WEATHER_NO_DEPTH_WRITE} is that state: the particle program and format,
	 * {@code TRANSLUCENT} blending and a depth test without writes (it also disables culling).
	 */
	private static final RenderType CUBE_PARTICLE = RenderType.create(createLayerName("cube_particle"),
		RenderSetup.builder(RenderPipelines.WEATHER_NO_DEPTH_WRITE)
			.withTexture("Sampler0", CatnipSpecialTextures.BLANK.getId())
			.useLightmap()
			.sortOnUpload()
			.bufferSize(256)
			.createRenderSetup());

	/**
	 * Chain conveyor chains. The old shard was {@code RENDERTYPE_CUTOUT_MIPPED}, whose fragment
	 * stage discards below 0.5 - which is {@code CUTOUT_BLOCK}'s {@code ALPHA_CUTOUT} in 26.1 - over
	 * a mipmapped, unblurred texture. {@code COLOR_DEPTH_WRITE} was the default write mask and needs
	 * no expression.
	 */
	private static final Function<Identifier, RenderType> CHAIN = Util.memoize(texture -> RenderType
		.create("chain_conveyor_chain", RenderSetup.builder(RenderPipelines.CUTOUT_BLOCK)
			.withTexture("Sampler0", texture, RenderTypes::blockSheetMipped)
			.useLightmap()
			.useOverlay()
			.sortOnUpload()
			.bufferSize(256)
			.createRenderSetup()));

	public static BiFunction<Identifier, Boolean, RenderType> TRAIN_MAP = Util.memoize(RenderTypes::getTrainMap);

	private static RenderType getTrainMap(Identifier location, boolean linearFiltering) {
		return RenderType.create("create_train_map", RenderSetup.builder(TRAIN_MAP_PIPELINE)
			.withTexture("Sampler0", location,
				() -> RenderSystem.getSamplerCache()
					.getClampToEdge(linearFiltering ? FilterMode.LINEAR : FilterMode.NEAREST))
			.useLightmap()
			.sortOnUpload()
			.bufferSize(256)
			.createRenderSetup());
	}

	public static RenderType entitySolidBlockMipped() {
		return ENTITY_SOLID_BLOCK_MIPPED;
	}

	public static RenderType entityCutoutBlockMipped() {
		return ENTITY_CUTOUT_BLOCK_MIPPED;
	}

	public static RenderType entityTranslucentBlockMipped() {
		return ENTITY_TRANSLUCENT_BLOCK_MIPPED;
	}

	public static RenderType additive() {
		return ADDITIVE;
	}

	public static RenderType itemGlowingSolid() {
		return ITEM_GLOWING_SOLID;
	}

	public static RenderType itemGlowingTranslucent() {
		return ITEM_GLOWING_TRANSLUCENT;
	}

	public static RenderType cubeParticle() {
		return CUBE_PARTICLE;
	}

	public static RenderType chain(Identifier location) {
		return CHAIN.apply(location);
	}

	private static String createLayerName(String name) {
		return Create.ID + ":" + name;
	}

	private RenderTypes() {}

}
