package com.simibubi.create.foundation.render;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Taken from EntityRendererManager
 *
 * 26.1.2 splits this in two. The flat shadow Create draws under items on a belt has no vanilla
 * equivalent - it is a fixed quad rather than a projection onto the blocks below - so it goes through
 * {@code submitCustomGeometry} with the shadow render type. The projected shadow does have one, and uses
 * it: the blocks are sampled during extraction into {@link EntityRenderState.ShadowPiece}s, and vanilla's
 * own shadow feature draws them.
 */
public class ShadowRenderHelper {

	private static final RenderType SHADOW_LAYER =
		RenderTypes.entityShadow(Identifier.withDefaultNamespace("textures/misc/shadow.png"));

	/** A flat shadow quad, for things that float a fixed distance above a surface. */
	public static void submitShadow(PoseStack matrixStack, SubmitNodeCollector collector, float opacity,
		float radius) {
		float alpha = opacity / 2;
		collector.submitCustomGeometry(matrixStack, SHADOW_LAYER, (pose, builder) -> {
			shadowVertex(pose, builder, alpha, -1 * radius, 0, -1 * radius, 0, 0);
			shadowVertex(pose, builder, alpha, -1 * radius, 0, 1 * radius, 0, 1);
			shadowVertex(pose, builder, alpha, 1 * radius, 0, 1 * radius, 1, 1);
			shadowVertex(pose, builder, alpha, 1 * radius, 0, -1 * radius, 1, 0);
		});
	}

	/**
	 * Samples the blocks a shadow falls on. Extraction only - it reads the world.
	 *
	 * The conditions are the ones the old loop used, which are also the ones vanilla's own
	 * {@code extractShadowPiece} uses: a visible block below, brightness above three, a full collision
	 * shape, and a non-empty voxel shape.
	 */
	public static List<EntityRenderState.ShadowPiece> extractShadowPieces(LevelReader world, Vec3 pos, float opacity,
		float radius) {

		List<EntityRenderState.ShadowPiece> pieces = new ArrayList<>();

		double x = pos.x();
		double y = pos.y();
		double z = pos.z();
		int i = Mth.floor(x - radius);
		int j = Mth.floor(x + radius);
		int k = Mth.floor(y - radius);
		int l = Mth.floor(y);
		int i1 = Mth.floor(z - radius);
		int j1 = Mth.floor(z + radius);

		for (BlockPos blockpos : BlockPos.betweenClosed(new BlockPos(i, k, i1), new BlockPos(j, l, j1))) {
			BlockPos below = blockpos.below();
			BlockState belowState = world.getBlockState(below);
			if (belowState.getRenderShape() == RenderShape.INVISIBLE)
				continue;
			int brightness = world.getMaxLocalRawBrightness(blockpos);
			if (brightness <= 3)
				continue;
			if (!belowState.isCollisionShapeFullBlock(world, below))
				continue;
			VoxelShape shape = belowState.getShape(world, below);
			if (shape.isEmpty())
				continue;

			float depth = opacity - (float) (y - blockpos.getY()) * 0.5F;
			float alpha = Mth.clamp(depth * 0.5F * Lightmap.getBrightness(world.dimensionType(), brightness), 0, 1);
			pieces.add(new EntityRenderState.ShadowPiece((float) (blockpos.getX() - x), (float) (blockpos.getY() - y),
				(float) (blockpos.getZ() - z), shape, alpha));
		}

		return pieces;
	}

	/** Hands sampled pieces to vanilla's shadow pass. */
	public static void submitShadow(PoseStack matrixStack, SubmitNodeCollector collector, float radius,
		List<EntityRenderState.ShadowPiece> pieces) {
		if (pieces.isEmpty())
			return;
		collector.submitShadow(matrixStack, radius, pieces);
	}

	private static void shadowVertex(PoseStack.Pose entry, VertexConsumer builder, float alpha, float x, float y,
		float z, float u, float v) {
		builder.addVertex(entry.pose(), x, y, z)
			.setColor(1.0F, 1.0F, 1.0F, alpha)
			.setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(LightCoordsUtil.FULL_BRIGHT)
			.setNormal(entry.copy(), 0.0F, 1.0F, 0.0F);
	}

}
