package com.simibubi.create.foundation.map;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.map.IMapDecorationRenderer;

/**
 * Train station markers on maps: a larger, unrotated icon and the station name centred below it.
 *
 * <p>PORT(26.1): map decorations are drawn from an extracted {@link MapRenderState.MapDecorationRenderState} and
 * submitted, like vanilla's MapRenderer does - the icon as custom geometry with the text render type, the name with
 * {@code submitText} in the following order slot. Transforms, colours and the shadowless name are Create's 1.21.1 ones.
 */
public class StationMapDecorationRenderer implements IMapDecorationRenderer {
	@Override
	public boolean render(MapRenderState.MapDecorationRenderState decoration, PoseStack poseStack, SubmitNodeCollector collector,
		MapRenderState mapRenderState, TextureAtlas decorationSprites, boolean inItemFrame, int packedLight, int index) {
		poseStack.pushPose();

		poseStack.translate(decoration.x / 2D + 64.0, decoration.y / 2D + 64.0, -0.02D);

		TextureAtlasSprite sprite = decoration.atlasSprite;
		if (sprite != null) {
			poseStack.pushPose();
			poseStack.translate(0.5f, 0f, 0);
			poseStack.scale(4.5F, 4.5F, 3.0F);
			float z = index * -0.001f;
			collector.submitCustomGeometry(poseStack, RenderTypes.text(sprite.atlasLocation()), (pose, buffer) -> {
				buffer.addVertex(pose, -1.0F, 1.0F, z).setColor(-1).setUv(sprite.getU0(), sprite.getV0()).setLight(packedLight);
				buffer.addVertex(pose, 1.0F, 1.0F, z).setColor(-1).setUv(sprite.getU1(), sprite.getV0()).setLight(packedLight);
				buffer.addVertex(pose, 1.0F, -1.0F, z).setColor(-1).setUv(sprite.getU1(), sprite.getV1()).setLight(packedLight);
				buffer.addVertex(pose, -1.0F, -1.0F, z).setColor(-1).setUv(sprite.getU0(), sprite.getV1()).setLight(packedLight);
			});
			poseStack.popPose();
		}

		Component name = decoration.name;
		if (name != null) {
			Font font = Minecraft.getInstance().font;
			float width = font.width(name);
			poseStack.pushPose();
			poseStack.translate(0, 6.0D, -0.005F);
			poseStack.scale(0.8f, 0.8f, 1.0F);
			poseStack.translate(-width / 2f + .5f, 0, 0);
			collector.order(1)
				.submitText(poseStack, 0.0F, 0.0F, name.getVisualOrderText(), false, Font.DisplayMode.NORMAL, packedLight, -1,
					Integer.MIN_VALUE, 0);
			poseStack.popPose();
		}

		poseStack.popPose();
		return true;
	}
}
