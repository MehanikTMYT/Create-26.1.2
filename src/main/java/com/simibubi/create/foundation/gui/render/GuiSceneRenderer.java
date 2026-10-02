package com.simibubi.create.foundation.gui.render;

import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.List;
import java.util.ArrayList;
import com.mojang.blaze3d.vertex.PoseStack;

import net.createmod.catnip.api.client.level.SinglePosVirtualBlockGetter;
import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a {@link GuiSceneRenderState} into its picture-in-picture texture.
 *
 * <p>The base class leaves the stack at the texture's top centre, scaled to GUI pixels with z flipped; this undoes
 * the flip (so the scene keeps the 1.21 GUI convention: x right, y down, z towards the viewer) and moves the
 * scene's bounds onto the texture. Block models are buffered the way Catnip's own GUI block renderer does
 * (cutout / translucent block-item sheets - the item pipeline - and a full-bright virtual level); items and block entities go through the
 * feature dispatcher, as vanilla's GUI entity renderer does, so everything shares the texture's depth buffer.
 */
public class GuiSceneRenderer extends PictureInPictureRenderer<GuiSceneRenderState> {

	public GuiSceneRenderer(MultiBufferSource.BufferSource bufferSource) {
		super(bufferSource);
	}

	@Override
	public Class<GuiSceneRenderState> getRenderStateClass() {
		return GuiSceneRenderState.class;
	}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return 0;
	}

	@Override
	protected void renderToTexture(GuiSceneRenderState scene, PoseStack ms) {
		Minecraft mc = Minecraft.getInstance();
		FeatureRenderDispatcher features = mc.gameRenderer.getFeatureRenderDispatcher();
		CameraRenderState camera = new CameraRenderState();
		SinglePosVirtualBlockGetter level = SinglePosVirtualBlockGetter.createFullBright();

		ms.scale(1, 1, -1);
		ms.translate(-scene.x0() - (scene.x1() - scene.x0()) / 2f, -scene.y0(), -scene.zCenter());
		scene.lighting()
			.apply();

		for (GuiSceneRenderState.Element element : scene.elements()) {
			ms.pushPose();
			ms.mulPose(element.pose());
			if (element.drawer() != null) {
				element.drawer()
					.draw(ms, bufferSource);
			} else if (element.item() != null) {
				element.item()
					.submit(ms, features.getSubmitNodeStorage(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
			} else if (element.state() != null) {
				drawModel(element, element.state(), level, ms);
				if (element.blockEntity() != null)
					mc.getBlockEntityRenderDispatcher()
						.submit(element.blockEntity(), ms, features.getSubmitNodeStorage(), camera);
			}
			ms.popPose();
		}

		bufferSource.endBatch();
		features.renderAllFeatures();
	}

	private static final Direction[] FACES_AND_GENERAL = { Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
		Direction.WEST, Direction.EAST, null };

	/**
	 * Draws a block model the way 1.21's GUI block elements did (ModelBlockRenderer#renderModel): every quad at full
	 * brightness, no overlay, coloured only by the element colour - shading comes from the scene's GUI lighting, not
	 * from world-style face shade and ambient occlusion (which a level-lighting bufferer would bake into the
	 * vertex colours). Each quad goes to its own item render type, as vanilla's item renderer does.
	 */
	private void drawModel(GuiSceneRenderState.Element element, BlockState state, SinglePosVirtualBlockGetter level,
		PoseStack ms) {
		BlockStateModel model = element.partial() != null ? element.partial()
			.get()
			: Minecraft.getInstance()
				.getModelManager()
				.getBlockStateModelSet()
				.get(state);
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(42L), parts);

		QuadInstance instance = new QuadInstance();
		instance.setColor(element.color());
		instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
		instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
		for (BlockStateModelPart part : parts)
			for (Direction face : FACES_AND_GENERAL)
				for (BakedQuad quad : part.getQuads(face))
					bufferSource.getBuffer(quad.materialInfo()
							.itemRenderType())
						.putBakedQuad(ms.last(), quad, instance);

		if (element.partial() == null && !state.getFluidState()
			.isEmpty()) {
			level.blockState(state);
			ModClientHooksHelper.INSTANCE.renderFullFluidState(ms, bufferSource, state.getFluidState());
		}
	}


	@Override
	protected String getTextureLabel() {
		return "create:gui_scene";
	}
}
