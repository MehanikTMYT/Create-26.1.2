package com.simibubi.create.content.kinetics.saw;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxes;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The saw's blade, the shaft behind it, the items on its table, and its filter slot.
 *
 * A saw is not a smart renderer, but it does show a filter, so it owns the slot pool rather than
 * inheriting it. It is a kinetic state because the shaft it drives turns with the network.
 */
public class SawRendererState extends KineticBlockEntityRenderState {

	/** One item sitting on the saw's table. */
	public static class TableItem {
		public final RenderedItem item = new RenderedItem();
		public int slot;
		public int renderedIndex;
		public boolean isPackage;
	}

	public final ValueBoxes valueBoxes = new ValueBoxes();

	public PartialModel blade;
	public boolean rotateBlade;

	public boolean drawShaft;
	public boolean shaftIsHalf;
	public BlockState shaftState;

	public boolean drawItems;
	public boolean alongZ;
	public float itemOffset;
	public int outputs;
	public final List<TableItem> items = new ArrayList<>();
}
