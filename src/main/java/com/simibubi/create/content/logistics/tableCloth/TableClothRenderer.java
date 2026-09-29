package com.simibubi.create.content.logistics.tableCloth;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.depot.DepotItemRenderState;
import com.simibubi.create.content.logistics.depot.DepotRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class TableClothRenderer
	extends SmartBlockEntityRenderer<TableClothBlockEntity, TableClothRenderer.State> {

	/** The price tag, if this cloth is a shop, and the wares laid out on it. */
	public static class State extends SmartBlockEntityRenderState {
		public float rotationInRadians;
		public boolean shop;
		public PartialModel priceTag;
		public final List<DepotItemRenderState> wares = new ArrayList<>();
	}

	private final ItemModelResolver itemModelResolver;

	public TableClothRenderer(Context context) {
		super(context);
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(TableClothBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.wares.clear();
		state.rotationInRadians = Mth.DEG_TO_RAD * (180 - be.facing.toYRot());
		state.shop = be.isShop();
		if (state.shop)
			state.priceTag = be.sideOccluded ? AllPartialModels.TABLE_CLOTH_PRICE_TOP
				: AllPartialModels.TABLE_CLOTH_PRICE_SIDE;

		Vec3 itemPosition = Vec3.atCenterOf(be.getBlockPos());
		for (ItemStack entry : be.getItemsForRender()) {
			DepotItemRenderState item = new DepotItemRenderState();
			DepotRenderer.extractItem(itemModelResolver, entry, be.getLevel(), itemPosition, cameraPosition, 0, 0,
				false, 0, true, item);
			state.wares.add(item);
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		if (state.shop)
			SuperBufferSubmit.submit(collector, ms, RenderTypes.cutoutMovingBlock(),
				CachedBuffers.partial(state.priceTag, state.blockState)
					.rotateCentered(state.rotationInRadians, Direction.UP)
					.light(state.lightCoords));

		ms.pushPose();
		TransformStack.of(ms)
			.rotateCentered(state.rotationInRadians, Direction.UP);

		int size = state.wares.size();
		for (int i = 0; i < size; i++) {
			DepotItemRenderState item = state.wares.get(i);
			ms.pushPose();
			ms.translate(0.5f, 3 / 16f, 0.5f);

			if (size > 1) {
				ms.mulPose(Axis.YP.rotationDegrees(i * (360f / size) + 45f));
				ms.translate(0, i % 2 == 0 ? -0.005 : 0, 5 / 16f);
				ms.mulPose(Axis.YP.rotationDegrees(-i * (360f / size) - 45f));
			}

			if (!item.item.blockItem)
				TransformStack.of(ms)
					.rotate(-state.rotationInRadians + Mth.PI, Direction.UP);

			DepotRenderer.submitItem(item, ms, collector, state.lightCoords);
			ms.popPose();
		}

		ms.popPose();
	}

}
