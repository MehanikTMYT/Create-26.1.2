package com.simibubi.create.content.kinetics.base;

import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;

import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything a rotating kinetic block needs in order to be drawn without its block entity.
 *
 * The rotation used to be worked out in the middle of the draw, from the block entity's speed and the
 * world's render time. Both are gone by submission time, so the finished angle travels here instead -
 * as do the tint and the render type, which had the same problem for the same reason.
 */
public class KineticBlockEntityRenderState extends CreateBlockEntityRenderState {

	/**
	 * True when Flywheel has taken this block over.
	 *
	 * The old renderer returned early on the same condition. The check reads the level, so it is made
	 * during extraction and the early-out simply moves to the other side of the carry.
	 */
	public boolean visualized;

	/** The state whose model is being spun - not always the block's own. */
	public BlockState renderedBlockState = Blocks.AIR.defaultBlockState();

	/** Which pass the spun model belongs in. */
	public RenderType renderType = RenderTypes.cutoutMovingBlock();

	/** Rotation in radians for this frame, already folded together from speed, time and offset. */
	public float angle;

	/** The axis the model turns about. */
	public Direction.Axis rotationAxis = Direction.Axis.Y;

	/** Tint: white normally, a stress warning colour under load, or a network colour while debugging. */
	public Color color = Color.WHITE;
}
