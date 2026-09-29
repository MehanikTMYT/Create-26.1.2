package com.simibubi.create.foundation.blockEntity.behaviour;

import org.joml.Matrix3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.simpleRelays.AbstractSimpleShaftBlock;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the filter and frequency items that sit in the little boxes on Create's blocks.
 *
 * Split in two halves by the 26.1.2 renderer contract: the {@code extract} methods resolve an item
 * against its model while the world is still readable, and the {@code submit} methods place the result.
 * The geometry between them is unchanged - it is all constant, so it stayed on the drawing side.
 */
public class ValueBoxRenderer {

	/**
	 * Records where a slot sits, as a matrix relative to the block's own origin.
	 *
	 * {@link ValueBoxTransform#transform} reads the world, so it has to run during extraction; applying
	 * it to a scratch stack that starts at identity leaves exactly the local matrix behind.
	 */
	public static void captureTransform(ValueBoxTransform positioning, LevelAccessor level, BlockPos pos,
		BlockState blockState, PoseStack scratch, ValueBoxRenderState out) {
		scratch.pushPose();
		positioning.transform(level, pos, blockState, scratch);
		out.transform.set(scratch.last()
			.pose());
		scratch.popPose();
	}

	/**
	 * Resolves an item for the ordinary upright slot.
	 *
	 * The scale and depth nudge used to be read off the baked model's {@code isGui3d()}, which was
	 * {@code guiLight.lightLikeBlock()} underneath. That flag survives 26.1.2 as
	 * {@link net.minecraft.client.renderer.item.ItemStackRenderState#usesBlockLight()}, fed from
	 * {@code getTopGuiLight().lightLikeBlock()} - the same source, so the sizing is unchanged.
	 */
	public static void extractItemIntoValueBox(ItemModelResolver resolver, ItemStack filter, Level level,
		ValueBoxRenderState out) {
		resolver.updateForTopItem(out.item, filter, ItemDisplayContext.FIXED, level, null, 0);
		out.flat = false;

		boolean blockItem = out.item.usesBlockLight();
		out.scale = (!blockItem ? .5f : 1f) + 1 / 64f;
		out.zOffset = (!blockItem ? -.15f : 0) + customZOffset(filter.getItem());
	}

	/** Resolves an item for the squashed, sprite-like slot used on contraption controls. */
	public static void extractFlatItemIntoValueBox(ItemModelResolver resolver, ItemStack filter, Level level,
		ValueBoxRenderState out) {
		resolver.updateForTopItem(out.item, filter, ItemDisplayContext.GUI, level, null, 0);
		out.flat = true;
	}

	/** Places one resolved slot. {@code ms} is expected to sit at the block's own origin. */
	public static void submitValueBox(ValueBoxRenderState box, PoseStack ms, SubmitNodeCollector collector,
		int light) {
		if (box.item.isEmpty())
			return;

		ms.pushPose();
		ms.mulPose(box.transform);
		if (box.flat)
			submitFlat(box, ms, collector, light);
		else
			submitUpright(box, ms, collector, light);
		ms.popPose();
	}

	private static void submitUpright(ValueBoxRenderState box, PoseStack ms, SubmitNodeCollector collector,
		int light) {
		ms.scale(box.scale, box.scale, box.scale);
		ms.translate(0, 0, box.zOffset);
		box.item.submit(ms, collector, light, OverlayTexture.NO_OVERLAY, 0);
	}

	private static void submitFlat(ValueBoxRenderState box, PoseStack ms, SubmitNodeCollector collector, int light) {
		int bl = light >> 4 & 0xf;
		int sl = light >> 20 & 0xf;
		int itemLight = Mth.floor(sl + .5) << 20 | (Mth.floor(bl + .5) & 0xf) << 4;

		ms.pushPose();
		TransformStack.of(ms)
			.rotateXDegrees(230);
		Matrix3f copy = new Matrix3f(ms.last()
			.normal());
		ms.popPose();

		ms.pushPose();
		TransformStack.of(ms)
			.translate(0, 0, -1 / 4f)
			.translate(0, 0, 1 / 32f + .001)
			.rotateYDegrees(180);

		PoseStack squashedMS = new PoseStack();
		squashedMS.last()
			.pose()
			.mul(ms.last()
				.pose());
		squashedMS.scale(.5f, .5f, 1 / 1024f);
		squashedMS.last()
			.normal()
			.set(copy);
		box.item.submit(squashedMS, collector, itemLight, OverlayTexture.NO_OVERLAY, 0);

		ms.popPose();
	}

	@SuppressWarnings("deprecation")
	private static float customZOffset(Item item) {
		float nudge = -.1f;
		if (item instanceof BlockItem) {
			Block block = ((BlockItem) item).getBlock();
			if (block instanceof AbstractSimpleShaftBlock)
				return nudge;
			if (block instanceof FenceBlock)
				return nudge;
			if (block.builtInRegistryHolder()
				.is(BlockTags.BUTTONS))
				return nudge;
			if (block == Blocks.END_ROD)
				return nudge;
		}
		return 0;
	}

}
