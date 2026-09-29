package com.simibubi.create.foundation.blockEntity.behaviour;

import org.joml.Matrix4f;

import net.minecraft.client.renderer.item.ItemStackRenderState;

/**
 * One filter or frequency item, resolved during extraction and waiting to be drawn.
 *
 * A value box used to be drawn straight off the block entity: the behaviour was asked for its filter,
 * the slot transform was applied to the live pose stack, and the item renderer drew the stack. None of
 * that can happen during submission any more, so the whole decision is made while the block entity is
 * still in reach and only the result travels here.
 *
 * {@link #transform} is the slot transform alone - the matrix {@link ValueBoxTransform#transform} leaves
 * behind when applied to an identity stack. Everything that follows it is constant geometry and stays in
 * the submission code, so this object carries no more than it has to.
 */
public class ValueBoxRenderState {

	/** The item, already resolved against its model. */
	public final ItemStackRenderState item = new ItemStackRenderState();

	/** Where the slot sits on the block, relative to the block's own origin. */
	public final Matrix4f transform = new Matrix4f();

	/** True for the squashed, sprite-like presentation used on contraption controls. */
	public boolean flat;

	/**
	 * Uniform scale for the upright presentation.
	 *
	 * Depends on whether the item's model lights like a block, which is only known once the model has
	 * been resolved - hence its home here rather than at the draw.
	 */
	public float scale = 1;

	/** Depth nudge for items whose model sits proud of the slot. */
	public float zOffset;
}
