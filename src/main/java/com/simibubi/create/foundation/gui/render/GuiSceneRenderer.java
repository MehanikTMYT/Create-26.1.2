package com.simibubi.create.foundation.gui.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.createmod.catnip.api.client.level.SinglePosVirtualBlockGetter;
import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.createmod.catnip.api.client.render.model.BakedModelBufferer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a {@link GuiSceneRenderState} into its picture-in-picture texture.
 *
 * <p>The base class leaves the stack at the texture's top centre, scaled to GUI pixels with z flipped; this undoes
 * the flip (so the scene keeps the 1.21 GUI convention: x right, y down, z towards the viewer) and moves the
 * scene's bounds onto the texture. Block models are buffered the way Catnip's own GUI block renderer does
 * (cutout / translucent block-item sheets, full-bright virtual level); items and block entities go through the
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

	private void drawModel(GuiSceneRenderState.Element element, BlockState state, SinglePosVirtualBlockGetter level,
		PoseStack ms) {
		BlockStateModel model = element.partial() != null ? element.partial()
			.get()
			: Minecraft.getInstance()
				.getModelManager()
				.getBlockStateModelSet()
				.get(state);
		level.blockState(state);
		int color = element.color();
		BakedModelBufferer.bufferModel(model, BlockPos.ZERO, level, state, ms, (layer, shade) -> {
			var buffer = bufferSource.getBuffer(layer == ChunkSectionLayer.TRANSLUCENT ? Sheets.translucentBlockItemSheet()
				: Sheets.cutoutBlockSheet());
			return color == -1 ? buffer : new TintingVertexConsumer(buffer, color);
		});
		if (element.partial() == null && !state.getFluidState()
			.isEmpty())
			ModClientHooksHelper.INSTANCE.renderFullFluidState(ms, bufferSource, state.getFluidState());
	}

	@Override
	protected String getTextureLabel() {
		return "create:gui_scene";
	}
}
