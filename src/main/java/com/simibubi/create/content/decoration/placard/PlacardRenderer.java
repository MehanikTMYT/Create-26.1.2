package com.simibubi.create.content.decoration.placard;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.CreateBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.RenderedItem;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

public class PlacardRenderer extends SafeBlockEntityRenderer<PlacardBlockEntity, PlacardRenderer.State> {

	/** The framed item and the face of the block it is pinned to. */
	public static class State extends CreateBlockEntityRenderState {
		public final RenderedItem item = new RenderedItem();
		public Direction facing = Direction.NORTH;
		public AttachFace face = AttachFace.WALL;
	}

	private final ItemModelResolver itemModelResolver;

	public PlacardRenderer(BlockEntityRendererProvider.Context context) {
		itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(PlacardBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		state.item.clear();

		ItemStack heldItem = be.getHeldItem();
		if (heldItem.isEmpty())
			return;

		BlockState blockState = be.getBlockState();
		state.facing = blockState.getValue(PlacardBlock.FACING);
		state.face = blockState.getValue(PlacardBlock.FACE);
		state.item.resolve(itemModelResolver, heldItem, be.getLevel(), ItemDisplayContext.FIXED, 0);
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.item.present)
			return;

		AttachFace face = state.face;
		ms.pushPose();
		TransformStack.of(ms)
			.center()
			.rotate((face == AttachFace.CEILING ? Mth.PI : 0)
				+ AngleHelper.rad(180 + AngleHelper.horizontalAngle(state.facing)), Direction.UP)
			.rotate(face == AttachFace.CEILING ? -Mth.PI / 2 : face == AttachFace.FLOOR ? Mth.PI / 2 : 0,
				Direction.EAST)
			.translate(0, 0, 4.5 / 16f)
			.scale(state.item.blockItem ? .5f : .375f);
		state.item.submit(ms, collector, state.lightCoords);
		ms.popPose();
	}

}
