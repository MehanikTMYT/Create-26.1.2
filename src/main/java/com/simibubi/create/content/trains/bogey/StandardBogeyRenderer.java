package com.simibubi.create.content.trains.bogey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Iterate;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * Every buffer here comes from {@code deferredPartial}/{@code deferredBlock}, not the cached
 * {@code partial}/{@code block} entry points - the same model gets drawn multiple times per bogey
 * (two shaft ends, two wheels), and each of those is its own deferred submission with its own
 * transform. Sharing one mutable buffer across them would let the last transform win for all of
 * them, since submission now runs after every call in this method has already mutated it.
 */
public class StandardBogeyRenderer implements BogeyRenderer {
	@Override
	public void render(CompoundTag bogeyData, float wheelAngle, float partialTick, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean inContraption) {
		RenderType renderType = RenderTypes.cutoutMovingBlock();

		for (int i : Iterate.zeroAndOne) {
			SuperByteBuffer shaft = CachedBuffers.deferredBlock(AllBlocks.SHAFT.getDefaultState()
					.setValue(ShaftBlock.AXIS, Direction.Axis.Z));
			shaft.translate(-.5f, .25f, i * -1)
					.center()
					.rotateZDegrees(wheelAngle)
					.uncenter()
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, shaft);
		}
	}

	public static class Small extends StandardBogeyRenderer {
		@Override
		public void render(CompoundTag bogeyData, float wheelAngle, float partialTick, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean inContraption) {
			super.render(bogeyData, wheelAngle, partialTick, poseStack, collector, light, overlay, inContraption);

			RenderType renderType = RenderTypes.cutoutMovingBlock();

			SuperByteBuffer frame = CachedBuffers.deferredPartial(AllPartialModels.BOGEY_FRAME, Blocks.AIR.defaultBlockState())
					.scale(1 - 1 / 512f)
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, frame);

			for (int side : Iterate.positiveAndNegative) {
				SuperByteBuffer wheels = CachedBuffers.deferredPartial(AllPartialModels.SMALL_BOGEY_WHEELS, Blocks.AIR.defaultBlockState());
				wheels.translate(0, 12 / 16f, side)
					.rotateXDegrees(wheelAngle)
					.light(light)
					.overlay(overlay);
				SuperBufferSubmit.submit(collector, poseStack, renderType, wheels);
			}
		}
	}

	public static class Large extends StandardBogeyRenderer {
		public static final float BELT_RADIUS_PX = 5f;
		public static final float BELT_RADIUS_IN_UV_SPACE = BELT_RADIUS_PX / 16f;

		@Override
		public void render(CompoundTag bogeyData, float wheelAngle, float partialTick, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean inContraption) {
			super.render(bogeyData, wheelAngle, partialTick, poseStack, collector, light, overlay, inContraption);

			RenderType renderType = RenderTypes.cutoutMovingBlock();

			for (int i : Iterate.zeroAndOne) {
				SuperByteBuffer secondaryShaft = CachedBuffers.deferredBlock(AllBlocks.SHAFT.getDefaultState()
						.setValue(ShaftBlock.AXIS, Direction.Axis.X));
				secondaryShaft.translate(-.5f, .25f, .5f + i * -2)
						.center()
						.rotateXDegrees(wheelAngle)
						.uncenter()
						.light(light)
						.overlay(overlay);
				SuperBufferSubmit.submit(collector, poseStack, renderType, secondaryShaft);
			}

			SuperByteBuffer drive = CachedBuffers.deferredPartial(AllPartialModels.BOGEY_DRIVE, Blocks.AIR.defaultBlockState())
					.scale(1 - 1 / 512f)
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, drive);

			float spriteSize = AllSpriteShifts.BOGEY_BELT.getTarget()
				.getV1()
				- AllSpriteShifts.BOGEY_BELT.getTarget()
				.getV0();

			float scroll = BELT_RADIUS_IN_UV_SPACE * Mth.DEG_TO_RAD * wheelAngle;
			scroll = scroll - Mth.floor(scroll);
			scroll = scroll * spriteSize * 0.5f;

			SuperByteBuffer belt = CachedBuffers.deferredPartial(AllPartialModels.BOGEY_DRIVE_BELT, Blocks.AIR.defaultBlockState())
					.scale(1 - 1 / 512f)
					.light(light)
					.overlay(overlay)
					.shiftUVScrolling(AllSpriteShifts.BOGEY_BELT, scroll);
			SuperBufferSubmit.submit(collector, poseStack, renderType, belt);

			SuperByteBuffer piston = CachedBuffers.deferredPartial(AllPartialModels.BOGEY_PISTON, Blocks.AIR.defaultBlockState())
					.translate(0, 0, 1 / 4f * Math.sin(AngleHelper.rad(wheelAngle)))
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, piston);

			SuperByteBuffer wheels = CachedBuffers.deferredPartial(AllPartialModels.LARGE_BOGEY_WHEELS, Blocks.AIR.defaultBlockState())
					.translate(0, 1, 0)
					.rotateXDegrees(wheelAngle)
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, wheels);

			SuperByteBuffer pin = CachedBuffers.deferredPartial(AllPartialModels.BOGEY_PIN, Blocks.AIR.defaultBlockState())
					.translate(0, 1, 0)
					.rotateXDegrees(wheelAngle)
					.translate(0, 1 / 4f, 0)
					.rotateXDegrees(-wheelAngle)
					.light(light)
					.overlay(overlay);
			SuperBufferSubmit.submit(collector, poseStack, renderType, pin);
		}
	}
}
