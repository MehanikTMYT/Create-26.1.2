package com.simibubi.create.content.kinetics.waterwheel;

import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelRenderer.ModelKey;

/**
 * The water wheel's re-skinned model is keyed by the wood the player built it from, which lives on
 * the block entity. The key is therefore read during extraction and carried, like every other piece
 * of block-entity state the submission pass can no longer reach.
 */
public class WaterWheelRenderState extends KineticBlockEntityRenderState {

	/** Identifies the generated model: size, orientation and material. */
	public ModelKey modelKey;

}
