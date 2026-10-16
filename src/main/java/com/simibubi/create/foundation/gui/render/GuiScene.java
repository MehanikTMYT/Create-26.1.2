package com.simibubi.create.foundation.gui.render;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.render.BlockToEntityVertexConsumer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.gui.ILightingSettings;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/**
 * A small 3D scene drawn into the GUI: blocks, partial models, fluids, items and block entities, each with its own
 * transform, rendered together into one picture-in-picture texture so they depth-test against each other.
 *
 * <p>PORT(26.1): GUI drawing became 2D ({@code Matrix3x2fStack}) and Catnip's {@code GuiGameElement} draws every
 * element into its own flat picture-in-picture box - its x/y/z rotations are a {@code TODO} and it has no partial
 * model element. Create's JEI animations, radial menus and several screens are 3D scenes, so they build a
 * {@code GuiScene} instead: {@link #pose()} is the 3D stack the old code kept on the GUI pose (GUI units, y down),
 * and each element applies the same transform Catnip's builders applied in 1.21 - translate, scale, local offset,
 * flip for GUI, rotation about the rotation offset (z included, as in 1.21: {@link Element#rotateBlock} turns about
 * the block centre). The scene's pixel bounds are computed from its elements; the GUI pose at {@link #submit} places
 * the result like any other GUI element.
 */
public final class GuiScene {

	private final GuiGraphicsExtractor graphics;
	private final PoseStack pose = new PoseStack();
	private final List<GuiSceneRenderState.Element> elements = new ArrayList<>();
	private ILightingSettings lighting = ILightingSettings.ITEMS_3D;

	private GuiScene(GuiGraphicsExtractor graphics) {
		this.graphics = graphics;
	}

	public static GuiScene of(GuiGraphicsExtractor graphics) {
		return new GuiScene(graphics);
	}

	/** The scene's own 3D transform, in GUI units relative to the current GUI pose. */
	public PoseStack pose() {
		return pose;
	}

	public GuiScene lighting(ILightingSettings lighting) {
		this.lighting = lighting;
		return this;
	}

	public Element block(BlockState state) {
		return new Element(this, Kind.BLOCK).state(state);
	}

	public Element block(BlockState state, @Nullable BlockEntity blockEntity) {
		Element element = block(state);
		element.blockEntity = blockEntity;
		return element;
	}

	public Element partial(PartialModel partial) {
		return partial(partial, Blocks.AIR.defaultBlockState());
	}

	public Element partial(PartialModel partial, BlockState referenceState) {
		Element element = new Element(this, Kind.PARTIAL).state(referenceState);
		element.partial = partial;
		return element;
	}

	public Element fluid(Fluid fluid) {
		return block(fluid.defaultFluidState()
			.createLegacyBlock()
			.setValue(LiquidBlock.LEVEL, 0));
	}

	public Element item(ItemStack stack) {
		Element element = new Element(this, Kind.ITEM);
		element.stack = stack;
		return element;
	}

	public Element item(ItemLike item) {
		return item(new ItemStack(item));
	}

	/** Custom geometry drawn with the scene's pose and buffers, at draw time (later in the frame). */
	@FunctionalInterface
	public interface Drawer {
		void draw(PoseStack ms, MultiBufferSource.BufferSource buffers);
	}

	/**
	 * Adds custom geometry at the scene's current pose. It runs when the scene is drawn, later in the frame, so it
	 * must only capture values it owns. For the scene's pixel bounds its model space is assumed to lie in the unit cube.
	 */
	public GuiScene draw(Drawer drawer) {
		elements.add(new GuiSceneRenderState.Element(new Matrix4f(pose.last()
			.pose()), null, null, null, null, drawer, -1, 1, 0));
		return this;
	}

	/**
	 * A prepared Create buffer (e.g. with UV scrolling) on the cutout block sheet. The buffer must be one of its own
	 * ({@code CachedBuffers.deferredPartial}) and not be changed afterwards.
	 */
	public GuiScene buffer(SuperByteBuffer buffer) {
		return draw((ms, buffers) -> BlockToEntityVertexConsumer.write(Sheets.cutoutBlockSheet()
			.format(), buffers.getBuffer(Sheets.cutoutBlockSheet()), ms.last()
			.pose(), consumer -> buffer.renderInto(ms, consumer)));
	}

	public boolean isEmpty() {
		return elements.isEmpty();
	}

	/** Hands the scene to the GUI. Nothing is drawn if no element was added. */
	public void submit() {
		if (elements.isEmpty())
			return;
		float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY,
			maxY = Float.NEGATIVE_INFINITY, minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
		Vector3f corner = new Vector3f();
		for (GuiSceneRenderState.Element element : elements) {
			for (int i = 0; i < 8; i++) {
				corner.set((i & 1) * element.boundsSize() - element.boundsOffset(),
					((i >> 1) & 1) * element.boundsSize() - element.boundsOffset(),
					((i >> 2) & 1) * element.boundsSize() - element.boundsOffset());
				element.pose()
					.transformPosition(corner);
				minX = Math.min(minX, corner.x);
				maxX = Math.max(maxX, corner.x);
				minY = Math.min(minY, corner.y);
				maxY = Math.max(maxY, corner.y);
				minZ = Math.min(minZ, corner.z);
				maxZ = Math.max(maxZ, corner.z);
			}
		}
		int x0 = (int) Math.floor(minX) - 1, y0 = (int) Math.floor(minY) - 1;
		int x1 = (int) Math.ceil(maxX) + 1, y1 = (int) Math.ceil(maxY) + 1;
		graphics.submitPictureInPictureRenderState(new GuiSceneRenderState(List.copyOf(elements), lighting,
			(minZ + maxZ) / 2, new Matrix3x2f(graphics.pose()), x0, y0, x1, y1, graphics.peekScissorStack()));
	}

	enum Kind {
		BLOCK, PARTIAL, ITEM
	}

	/** One element of a scene; mirrors the 1.21 {@code GuiGameElement} builder. Call {@link #add()} when done. */
	public static final class Element {
		private final GuiScene scene;
		private final Kind kind;
		private BlockState state = Blocks.AIR.defaultBlockState();
		private @Nullable BlockEntity blockEntity;
		private @Nullable PartialModel partial;
		private ItemStack stack = ItemStack.EMPTY;
		private float x, y, z, xLocal, yLocal, zLocal;
		private float xRot, yRot, zRot;
		private float scale = 1;
		private int color = 0xFFFFFF;
		private Vector3f rotationOffset = new Vector3f();

		private Element(GuiScene scene, Kind kind) {
			this.scene = scene;
			this.kind = kind;
		}

		private Element state(BlockState state) {
			this.state = state;
			return this;
		}

		public Element at(float x, float y) {
			return at(x, y, 0);
		}

		public Element at(float x, float y, float z) {
			this.x = x;
			this.y = y;
			this.z = z;
			return this;
		}

		public Element atLocal(double x, double y, double z) {
			this.xLocal = (float) x;
			this.yLocal = (float) y;
			this.zLocal = (float) z;
			return this;
		}

		public Element rotate(double xRot, double yRot, double zRot) {
			this.xRot = (float) xRot;
			this.yRot = (float) yRot;
			this.zRot = (float) zRot;
			return this;
		}

		/** Rotates about the block's centre (1.21's {@code rotateBlock}). */
		public Element rotateBlock(double xRot, double yRot, double zRot) {
			return rotate(xRot, yRot, zRot).withRotationOffset(new Vector3f(0.5f, 0.5f, 0.5f));
		}

		public Element withRotationOffset(Vector3f offset) {
			this.rotationOffset = offset;
			return this;
		}

		public Element scale(double scale) {
			this.scale = (float) scale;
			return this;
		}

		public Element color(int color) {
			this.color = color;
			return this;
		}

		public GuiScene add() {
			Matrix4f pose = new Matrix4f(scene.pose.last()
				.pose());
			pose.translate(x, y, z);
			pose.scale(scale);
			pose.translate(xLocal, yLocal, zLocal);
			pose.scale(1, -1, 1);
			applyRotation(pose);
			if (kind == Kind.ITEM) {
				// As 1.21's renderItemIntoGUI: after the element's rotation, move to the 16px slot centre (y is
				// already flipped) and scale to GUI item size.
				pose.translate(0, 0, 100);
				pose.translate(8, -8, 0);
				pose.scale(16);
				scene.elements.add(new GuiSceneRenderState.Element(pose, null, null, resolveItem(), null, null, -1, 1, 0.5f));
				return scene;
			}
			BlockEntityRenderState blockEntityState = null;
			if (blockEntity != null) {
				BlockState before = blockEntity.getBlockState();
				blockEntity.setBlockState(state);
				blockEntityState = Minecraft.getInstance()
					.getBlockEntityRenderDispatcher()
					.tryExtractRenderState(blockEntity, Minecraft.getInstance()
						.getDeltaTracker()
						.getRealtimeDeltaTicks(), null);
				blockEntity.setBlockState(before);
			}
			// A block entity may draw past its block (e.g. a toolbox lid); give it one block of margin.
			scene.elements.add(new GuiSceneRenderState.Element(pose, state, partial, null, blockEntityState, null,
				ARGB.opaque(color), blockEntityState == null ? 1 : 3, blockEntityState == null ? 0 : 1));
			return scene;
		}

		private void applyRotation(Matrix4f pose) {
			pose.translate(rotationOffset);
			pose.rotateZ((float) Math.toRadians(zRot));
			pose.rotateX((float) Math.toRadians(xRot));
			pose.rotateY((float) Math.toRadians(yRot));
			pose.translate(-rotationOffset.x, -rotationOffset.y, -rotationOffset.z);
		}

		private ItemStackRenderState resolveItem() {
			Minecraft mc = Minecraft.getInstance();
			ItemStackRenderState item = new ItemStackRenderState();
			mc.getItemModelResolver()
				.updateForTopItem(item, stack, ItemDisplayContext.GUI, CreateClientAccess.level(), CreateClientAccess.player(), 0);
			return item;
		}
	}
}
