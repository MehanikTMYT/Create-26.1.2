package com.simibubi.create.content.kinetics.belt;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Everything a belt shows: the belt surface itself, its pulley, and the items riding on it.
 *
 * A belt reads more of the world than any other Create renderer - the slope it sits on, the dye it was
 * painted with, how fast it is running, where each item has got to, how brightly each of those points is
 * lit, and whether it is inside a contraption or a Ponder scene. None of that is reachable during
 * submission, so it is all settled here first.
 */
public class BeltRenderState extends CreateBlockEntityRenderState {

	/** One layer of belt surface: the top, and for flat belts the bottom too. */
	public static class Layer {
		public PartialModel partial;
		public SpriteShiftEntry spriteShift;
		public boolean scrolling;
		public float scroll;
	}

	/** One item riding the belt, with the place and pose it had when the frame was extracted. */
	public static class Item {
		public final RenderedItem item = new RenderedItem();
		public Vec3 offset = Vec3.ZERO;
		public float sideOffset;
		public boolean alongX;
		public int angle;
		public int light;
		public boolean upright;
		public float uprightYRot;
		public boolean onSlope;
		public float slopeAngle;
		public boolean slopeAlongX;
		public boolean isPackage;
		public int stackCount;
		public long randomSeed;
	}

	// -- belt surface --
	public boolean drawBelt;
	public float yRot;
	public float zRot;
	public float xRot;
	public boolean diagonal;
	public final List<Layer> layers = new ArrayList<>();

	// -- pulley --
	public boolean drawPulley;
	public Direction pulleyDirection = Direction.UP;
	public Direction.Axis pulleyAxis = Direction.Axis.Y;
	public float pulleyAngle;
	public Color pulleyColor = Color.WHITE;

	// -- items --
	public boolean drawItems;
	public Vec3 beltStartOffset = Vec3.ZERO;
	public final List<Item> items = new ArrayList<>();

	public void clear() {
		drawBelt = false;
		drawPulley = false;
		drawItems = false;
		layers.clear();
		items.clear();
	}

	public Layer addLayer() {
		Layer layer = new Layer();
		layers.add(layer);
		return layer;
	}

	public Item addItem() {
		Item item = new Item();
		items.add(item);
		return item;
	}
}
