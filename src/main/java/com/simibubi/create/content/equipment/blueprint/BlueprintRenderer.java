package com.simibubi.create.content.equipment.blueprint;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.equipment.blueprint.BlueprintEntity.BlueprintSection;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.SuperBufferSubmit;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.data.Couple;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * PORT(26.1): render states. Extraction captures the size, rotation and each section's display items (resolved
 * through the item model resolver with the GUI display context, as before); submission replays the old transforms.
 * The blueprint mesh was drawn with {@code Sheets.solidBlockSheet()}, which 26.1 removed; the cutout block sheet
 * draws the same opaque mesh.
 */
public class BlueprintRenderer extends EntityRenderer<BlueprintEntity, BlueprintRenderer.State> {

	private final ItemModelResolver itemModelResolver;

	public BlueprintRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BlueprintEntity entity, State state, float pt) {
		super.extractRenderState(entity, state, pt);
		state.size = entity.size;
		state.yaw = entity.getYRot(pt);
		state.xRot = entity.getXRot();
		state.items.clear();
		for (int i = 0; i < entity.size * entity.size; i++) {
			Couple<ItemStack> displayItems = entity.getSection(i)
				.getDisplayItems();
			state.items.add(Couple.create(resolve(entity, displayItems.getFirst()), resolve(entity, displayItems.getSecond())));
		}
	}

	private ItemStackRenderState resolve(BlueprintEntity entity, ItemStack stack) {
		if (stack.isEmpty())
			return null;
		ItemStackRenderState itemState = new ItemStackRenderState();
		itemModelResolver.updateForTopItem(itemState, stack, ItemDisplayContext.GUI, entity.level(), null, 0);
		return itemState;
	}

	@Override
	public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		float yaw = state.yaw;
		int light = state.lightCoords;
		PartialModel partialModel = state.size == 3 ? AllPartialModels.CRAFTING_BLUEPRINT_3x3
			: state.size == 2 ? AllPartialModels.CRAFTING_BLUEPRINT_2x2 : AllPartialModels.CRAFTING_BLUEPRINT_1x1;
		SuperByteBuffer sbb = CachedBuffers.partial(partialModel, Blocks.AIR.defaultBlockState());
		sbb.rotateYDegrees(-yaw)
			.rotateXDegrees(90.0F + state.xRot)
			.translate(-.5, -1 / 32f, -.5);
		if (state.size == 2)
			sbb.translate(.5, 0, -.5);

		sbb.disableDiffuse()
			.light(light);
		SuperBufferSubmit.submit(collector, ms, Sheets.cutoutBlockSheet(), sbb);
		super.submit(state, ms, collector, camera);

		ms.pushPose();

		float fakeNormalXRotation = -15;
		int bl = light >> 4 & 0xf;
		int sl = light >> 20 & 0xf;
		boolean vertical = state.xRot != 0;
		if (state.xRot == -90)
			fakeNormalXRotation = -45;
		else if (state.xRot == 90 || yaw % 180 != 0) {
			bl /= 1.35;
			sl /= 1.35;
		}
		int itemLight = Mth.floor(sl + .5) << 20 | (Mth.floor(bl + .5) & 0xf) << 4;

		TransformStack.of(ms)
			.rotateYDegrees(vertical ? 0 : -yaw)
			.rotateXDegrees(fakeNormalXRotation);
		Matrix3f copy = new Matrix3f(ms.last()
			.normal());

		ms.popPose();
		ms.pushPose();

		TransformStack.of(ms)
			.rotateYDegrees(-yaw)
			.rotateXDegrees(state.xRot)
			.translate(0, 0, 1 / 32f + .001);

		if (state.size == 3)
			ms.translate(-1, -1, 0);

		PoseStack squashedMS = new PoseStack();
		squashedMS.last()
			.pose()
			.mul(ms.last()
				.pose());

		for (int x = 0; x < state.size; x++) {
			squashedMS.pushPose();
			for (int y = 0; y < state.size; y++) {
				Couple<ItemStackRenderState> displayItems = state.items.get(x * state.size + y);
				squashedMS.pushPose();
				squashedMS.scale(.5f, .5f, 1 / 1024f);
				displayItems.forEachWithContext((itemState, primary) -> {
					if (itemState == null)
						return;

					squashedMS.pushPose();
					if (!primary) {
						squashedMS.translate(0.325f, -0.325f, 1);
						squashedMS.scale(.625f, .625f, 1);
					}

					squashedMS.last()
						.normal()
						.set(copy);

					itemState.submit(squashedMS, collector, itemLight, OverlayTexture.NO_OVERLAY, state.outlineColor);
					squashedMS.popPose();
				});
				squashedMS.popPose();
				squashedMS.translate(1, 0, 0);
			}
			squashedMS.popPose();
			squashedMS.translate(0, 1, 0);
		}

		ms.popPose();
	}

	public static class State extends EntityRenderState {
		public int size;
		public float yaw;
		public float xRot;
		public final List<Couple<ItemStackRenderState>> items = new ArrayList<>();
	}

}
