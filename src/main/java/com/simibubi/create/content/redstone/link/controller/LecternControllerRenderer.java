package com.simibubi.create.content.redstone.link.controller;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The linked controller lying on a lectern.
 *
 * <p>The renderer used to fetch the item's model mid-render through
 * {@code ItemRenderer#getModel} and hand the resulting {@link CustomRenderedItemModel} to
 * {@link LinkedControllerItemRenderer}, which pulled the wrapped model back out of it. Neither step
 * survives 26.1: there is no {@code ItemRenderer}, and a code-drawn item is no longer a model that
 * carries its renderer - the renderer is installed on a layer and is handed what it needs.
 *
 * <p>So the wrapped model is looked up once, during extraction, and travels on the render state like
 * everything else this renderer reads. Unwrapping it here rather than inside the item renderer keeps
 * the lectern path and the in-hand path drawing the same geometry: in hand, that model is submitted
 * by {@link CustomRenderedItemModel} itself.
 */
public class LecternControllerRenderer
	extends SafeBlockEntityRenderer<LecternControllerBlockEntity, LecternControllerRenderer.LecternControllerRenderState> {

	public LecternControllerRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static class LecternControllerRenderState extends CreateBlockEntityRenderState {
		public boolean active;
		public boolean renderDepression;
		public Direction facing = Direction.NORTH;

		/** The controller's ordinary item model, already unwrapped. */
		public @Nullable ItemModel controllerModel;
	}

	@Override
	public LecternControllerRenderState createRenderState() {
		return new LecternControllerRenderState();
	}

	@Override
	protected void extractSafe(LecternControllerBlockEntity be, LecternControllerRenderState state, float partialTicks,
		Vec3 cameraPosition) {
		state.active = be.hasUser();
		state.renderDepression = be.isUsedBy(Minecraft.getInstance().player);
		state.facing = state.blockState.getValue(LecternControllerBlock.FACING);
		state.controllerModel = originalControllerModel();
	}

	@Override
	protected void submitSafe(LecternControllerRenderState state, PoseStack ms, SubmitNodeCollector collector,
		CameraRenderState camera) {
		ItemStack stack = AllItems.LINKED_CONTROLLER.asStack();
		ItemDisplayContext transformType = ItemDisplayContext.NONE;
		PartialItemModelRenderer renderer = PartialItemModelRenderer.of(ms, collector, state.lightCoords,
			OverlayTexture.NO_OVERLAY, stack, state.controllerModel);

		var msr = TransformStack.of(ms);

		ms.pushPose();
		msr.translate(0.5, 1.45, 0.5);
		msr.rotateYDegrees(AngleHelper.horizontalAngle(state.facing) - 90);
		msr.translate(0.28, 0, 0);
		msr.rotateZDegrees(-22.0f);
		LinkedControllerItemRenderer.renderInLectern(stack, renderer, transformType, ms, state.lightCoords,
			state.active, state.renderDepression);
		ms.popPose();
	}

	/**
	 * The model the controller would be drawn with if it were not code-drawn.
	 *
	 * <p>Item models are keyed by the id in the stack's {@code ITEM_MODEL} component, which is where
	 * {@code ModelSwapper} put the wrapper; unwrapping it is what {@code getOriginalModel} was for.
	 */
	private static @Nullable ItemModel originalControllerModel() {
		Identifier modelId = AllItems.LINKED_CONTROLLER.asStack()
			.get(DataComponents.ITEM_MODEL);
		if (modelId == null)
			return null;
		ItemModel model = Minecraft.getInstance()
			.getModelManager()
			.getItemModel(modelId);
		return model instanceof CustomRenderedItemModel wrapper ? wrapper.getOriginalModel() : model;
	}

}
