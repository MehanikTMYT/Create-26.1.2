package com.simibubi.create.content.trains.entity;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

public class CarriageContraptionEntityRenderer extends ContraptionEntityRenderer<CarriageContraptionEntity> {

	public CarriageContraptionEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public boolean shouldRender(CarriageContraptionEntity entity, Frustum clippingHelper, double cameraX,
		double cameraY, double cameraZ) {
		if (!entity.validForRender || entity.firstPositionUpdate)
			return false;

		Carriage carriage = entity.getCarriage();
		if (carriage != null)
			for (CarriageBogey bogey : carriage.bogeys)
				if (bogey != null)
					bogey.couplingAnchors.replace(v -> null);
		return super.shouldRender(entity, clippingHelper, cameraX, cameraY, cameraZ);
	}

	/**
	 * Keeps bogey coupling anchors in sync with the carriage's interpolated position every frame a
	 * carriage is actually rendered - this is bookkeeping other systems (coupling ropes) read, not a
	 * draw call, so it belongs entirely in extraction and needs no deferred half.
	 *
	 * <p>Bogey model geometry is extracted here too, for the non-Flywheel fallback the base class
	 * submits ({@link CarriageContraptionVisual} draws the same bogeys independently when Flywheel is
	 * active, and is left untouched). {@code style}/{@code size}/{@code bogeyData} are read from the
	 * live {@link CarriageBogey} here, in extraction, and travel onward as values.
	 */
	@Override
	public void extractRenderState(CarriageContraptionEntity entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);

		Carriage carriage = entity.getCarriage();
		if (carriage == null)
			return;

		Vec3 position = entity.getPosition(partialTicks);
		float viewYRot = entity.getViewYRot(partialTicks);
		float viewXRot = entity.getViewXRot(partialTicks);
		int bogeySpacing = carriage.bogeySpacing;
		Contraption contraption = entity.getContraption();

		List<BogeySubmission> bogeySubmissions = new ArrayList<>();

		carriage.bogeys.forEach(bogey -> {
			if (bogey == null)
				return;

			bogey.updateCouplingAnchor(position, viewXRot, viewYRot, bogeySpacing, partialTicks, bogey.isLeading);
			if (!carriage.isOnTwoBogeys())
				bogey.updateCouplingAnchor(position, viewXRot, viewYRot, bogeySpacing, partialTicks, !bogey.isLeading);

			BlockPos bogeyPos = bogey.isLeading ? BlockPos.ZERO
				: BlockPos.ZERO.relative(entity.getInitialOrientation()
					.getCounterClockWise(), bogeySpacing);
			if (contraption != null && contraption.isHiddenInPortal(bogeyPos))
				return;

			PoseStack scratch = new PoseStack();
			translateBogey(scratch, bogey, bogeySpacing, viewYRot, viewXRot, partialTicks);

			bogeySubmissions.add(new BogeySubmission(bogey.getStyle(), bogey.getSize(), bogey.bogeyData,
				bogey.wheelAngle.getValue(partialTicks), scratch.last()
					.copy(),
				getBogeyLightCoords(entity, bogey, partialTicks)));
		});

		state.bogeySubmissions = bogeySubmissions;
	}

	/** Still used by {@link CarriageContraptionVisual}, which draws bogeys through Flywheel, not this renderer. */
	public static void translateBogey(PoseStack ms, CarriageBogey bogey, int bogeySpacing, float viewYRot,
		float viewXRot, float partialTicks) {
		boolean selfUpsideDown = bogey.isUpsideDown();
		boolean leadingUpsideDown = bogey.carriage.leadingBogey().isUpsideDown();
		TransformStack.of(ms)
			.rotateYDegrees(viewYRot + 90)
			.rotateXDegrees(-viewXRot)
			.rotateYDegrees(180)
			.translate(0, 0, bogey.isLeading ? 0 : -bogeySpacing)
			.rotateYDegrees(-180)
			.rotateXDegrees(viewXRot)
			.rotateYDegrees(-viewYRot - 90)
			.rotateYDegrees(bogey.yaw.getValue(partialTicks))
			.rotateXDegrees(bogey.pitch.getValue(partialTicks))
			.translate(0, .5f, 0)
			.rotateZDegrees(selfUpsideDown ? 180 : 0)
			.translateY(selfUpsideDown != leadingUpsideDown ? 2 : 0);
	}

	public static int getBogeyLightCoords(CarriageContraptionEntity entity, CarriageBogey bogey, float partialTicks) {
		var anchorPosition = bogey.getAnchorPosition();

		var lightPos = BlockPos.containing(anchorPosition == null ? entity.getLightProbePosition(partialTicks) : anchorPosition);

		return LightCoordsUtil.pack(entity.level().getBrightness(LightLayer.BLOCK, lightPos),
			entity.level().getBrightness(LightLayer.SKY, lightPos));
	}

}
