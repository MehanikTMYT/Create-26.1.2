package com.simibubi.create.content.contraptions.render;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one contraption actor needs in order to be drawn, read while its gameplay state was still in
 * reach.
 *
 * <p>Actors used to draw straight out of {@link com.simibubi.create.content.contraptions.behaviour.MovementContext},
 * which is mutable gameplay state owned by the contraption and ticked on the client thread. Reading
 * it during submission compiles and is wrong in a way that is hard to see: the values arrive one
 * frame late, or half-updated, on parts that are moving.
 *
 * <p>Every actor therefore extends this with its own fields and fills them during extraction. The
 * two members here are the ones every actor needs, so they are not duplicated ten times.
 */
public class ActorRenderState {

	/** The moving frame this actor is drawn in, already translated to its own block position. */
	public ContraptionRenderFrame frame;

	/** The actor's block state, as it was at extraction time. */
	public BlockState blockState = Blocks.AIR.defaultBlockState();

	/** Level light at the actor's position inside the contraption's render world. */
	public int lightCoords;

}
