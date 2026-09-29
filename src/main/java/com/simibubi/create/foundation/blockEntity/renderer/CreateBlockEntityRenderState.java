package com.simibubi.create.foundation.blockEntity.renderer;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What Create's block-entity renderers carry from extraction to submission.
 *
 * In 26.1.2 a renderer no longer reads its block entity while drawing: {@code submit} is handed this
 * object and nothing else. So every field here is something a renderer used to reach for through the
 * block entity mid-render, and the list is deliberately short - anything only one renderer needs
 * belongs on that renderer's own state, not here.
 *
 * {@code valid} deserves its own note. The old {@code SafeBlockEntityRenderer} checked
 * {@code isInvalid(be)} at the top of every render and bailed out; that check cannot happen during
 * submission any more, because the block entity is gone by then. It is made once during extraction and
 * carried across, which preserves the behaviour exactly rather than dropping a guard that existed for
 * a reason: a block entity whose block has already become air must not draw.
 */
public class CreateBlockEntityRenderState extends BlockEntityRenderState {

	/** False when the block entity was already gone or air-backed at extraction time. */
	public boolean valid;

	/** The state of the block being rendered, as it was when extraction ran. */
	public BlockState blockState = Blocks.AIR.defaultBlockState();

	/**
	 * The partial tick of the frame this state was extracted for.
	 *
	 * Carried because Create's animations are computed from it and submission can no longer be passed
	 * the frame's own partial tick.
	 */
	public float partialTicks;

	/** True while rendering inside a Ponder scene, where several world-dependent shortcuts do not apply. */
	public boolean virtual;
}
