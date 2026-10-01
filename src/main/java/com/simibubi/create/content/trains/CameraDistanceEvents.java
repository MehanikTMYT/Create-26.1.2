package com.simibubi.create.content.trains;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

/**
 * Applies {@link CameraDistanceModifier} to the third-person camera.
 *
 * <p>PORT(26.1): replaces CameraMixin's @ModifyArg on Camera#setup's getMaxZoom argument. That argument is now the
 * result of NeoForge's CalculateDetachedCameraDistanceEvent, so scaling the event's distance is the same change
 * without a mixin.
 */
@EventBusSubscriber(Dist.CLIENT)
public class CameraDistanceEvents {
	@SubscribeEvent
	public static void scaleDetachedCameraDistance(CalculateDetachedCameraDistanceEvent event) {
		event.setDistance(event.getDistance() * CameraDistanceModifier.getMultiplier());
	}
}
