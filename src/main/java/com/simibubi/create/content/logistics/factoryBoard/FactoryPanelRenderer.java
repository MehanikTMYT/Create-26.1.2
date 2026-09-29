package com.simibubi.create.content.logistics.factoryBoard;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderState;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.render.CachedBuffers;
import com.simibubi.create.foundation.render.RenderTypes;
import com.simibubi.create.foundation.render.SuperBufferSubmit;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FactoryPanelRenderer
	extends SmartBlockEntityRenderer<FactoryPanelBlockEntity, FactoryPanelRenderer.State> {

	/** Which pass a panel piece belongs in. */
	public enum Pass {
		TRANSLUCENT, ADDITIVE, CUTOUT
	}

	/**
	 * One bulb or one segment of a connection line, with every decision already made.
	 *
	 * The panel's state - whether an ingredient is satisfied, whether a link points the other way, how
	 * brightly the bulb is glowing - lives on behaviours, which submission cannot reach. All of it is read
	 * here and comes out as a flat list of placements.
	 */
	public record Piece(PartialModel model, Pass pass, float yRot, float xRot, double tx, double ty, double tz,
		int light, boolean tinted, int color, boolean shiftUV) {
	}

	public static class State extends SmartBlockEntityRenderState {
		public final List<Piece> pieces = new ArrayList<>();
	}

	public FactoryPanelRenderer(Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected void extractSafe(FactoryPanelBlockEntity be, State state, float partialTicks, Vec3 cameraPosition) {
		super.extractSafe(be, state, partialTicks, cameraPosition);

		state.pieces.clear();

		for (FactoryPanelBehaviour behaviour : be.panels.values()) {
			if (!behaviour.isActive())
				continue;
			if (behaviour.getAmount() > 0)
				extractBulb(behaviour, state, partialTicks);
			for (FactoryPanelConnection connection : behaviour.targetedBy.values())
				extractPath(behaviour, connection, state, partialTicks);
			for (FactoryPanelConnection connection : behaviour.targetedByLinks.values())
				extractPath(behaviour, connection, state, partialTicks);
		}
	}

	private static void extractBulb(FactoryPanelBehaviour behaviour, State state, float partialTicks) {
		BlockState blockState = behaviour.blockEntity.getBlockState();
		float xRot = FactoryPanelBlock.getXRot(blockState) + Mth.PI / 2;
		float yRot = FactoryPanelBlock.getYRot(blockState);
		float glow = behaviour.bulb.getValue(partialTicks);
		boolean missingAddress = behaviour.isMissingAddress();

		PartialModel partial = behaviour.redstonePowered || missingAddress ? AllPartialModels.FACTORY_PANEL_RED_LIGHT
			: AllPartialModels.FACTORY_PANEL_LIGHT;

		double tx = behaviour.slot.xOffset * .5;
		double tz = behaviour.slot.yOffset * .5;

		state.pieces.add(new Piece(partial, Pass.TRANSLUCENT, yRot, xRot, tx, 0, tz,
			glow > 0.125f ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, false, 0, false));

		if (glow < .125f)
			return;

		glow = (float) (1 - (2 * Math.pow(glow - .75f, 2)));
		glow = Mth.clamp(glow, -1, 1);
		int component = (int) (200 * glow);
		int color = 0xFF000000 | component << 16 | component << 8 | component;

		state.pieces.add(new Piece(partial, Pass.ADDITIVE, yRot, xRot, tx, 0, tz, LightCoordsUtil.FULL_BRIGHT, true,
			color, false));
	}

	private static void extractPath(FactoryPanelBehaviour behaviour, FactoryPanelConnection connection, State state,
		float partialTicks) {

		BlockState blockState = behaviour.blockEntity.getBlockState();
		List<Direction> path = connection.getPath(behaviour.getWorld(), blockState, behaviour.getPanelPosition());
		float xRot = FactoryPanelBlock.getXRot(blockState) + Mth.PI / 2;
		float yRot = FactoryPanelBlock.getYRot(blockState);
		float glow = behaviour.bulb.getValue(partialTicks);

		FactoryPanelSupportBehaviour sbe = FactoryPanelBehaviour.linkAt(behaviour.getWorld(), connection);
		boolean displayLinkMode = sbe != null && sbe.blockEntity instanceof DisplayLinkBlockEntity;
		boolean redstoneLinkMode = sbe != null && sbe.blockEntity instanceof RedstoneLinkBlockEntity;
		boolean pathReversed = sbe != null && !sbe.isOutput();

		int color;
		float yOffset = 0;
		boolean success = connection.success;
		boolean dots = false;

		if (displayLinkMode) {
			// Display status
			color = 0x3C9852;
			dots = true;
		} else if (redstoneLinkMode) {
			// Link status
			color = pathReversed ? (behaviour.count == 0 ? 0x888898 : behaviour.satisfied ? 0xEF0000 : 0x580101)
				: (behaviour.redstonePowered ? 0xEF0000 : 0x580101);
			yOffset = 0.5f;
		} else {
			// Regular ingredient status
			color = behaviour.getIngredientStatusColor();
			yOffset = 1;
			yOffset += behaviour.promisedSatisfied ? 1 : behaviour.satisfied ? 0 : 2;
			if (!behaviour.redstonePowered && !behaviour.waitingForNetwork && glow > 0 && !behaviour.satisfied) {
				float p = (1 - (1 - glow) * (1 - glow));
				color = Color.mixColors(color, success ? 0xEAF2EC : 0xE5654B, p);
				if (!behaviour.satisfied && !behaviour.promisedSatisfied)
					yOffset += (success ? 1 : 2) * p;
			}
		}

		boolean shiftUV = !displayLinkMode && !redstoneLinkMode && !behaviour.isMissingAddress()
			&& !behaviour.waitingForNetwork && !behaviour.satisfied && !behaviour.redstonePowered;

		float currentX = 0;
		float currentZ = 0;

		for (int i = 0; i < path.size(); i++) {
			Direction direction = path.get(i);
			if (!pathReversed) {
				currentX += direction.getStepX() * .5;
				currentZ += direction.getStepZ() * .5;
			}

			boolean isArrowSegment = pathReversed ? i == path.size() - 1 : i == 0;
			PartialModel partial = (dots ? AllPartialModels.FACTORY_PANEL_DOTTED
				: isArrowSegment ? AllPartialModels.FACTORY_PANEL_ARROWS : AllPartialModels.FACTORY_PANEL_LINES)
					.get(pathReversed ? direction : direction.getOpposite());

			state.pieces.add(new Piece(partial, Pass.CUTOUT, yRot, xRot,
				behaviour.slot.xOffset * .5 + .25 + currentX,
				(yOffset + (direction.get2DDataValue() % 2) * 0.125f) / 512f,
				behaviour.slot.yOffset * .5 + .25 + currentZ, state.lightCoords, true, color, shiftUV));

			if (pathReversed) {
				currentX += direction.getStepX() * .5;
				currentZ += direction.getStepZ() * .5;
			}
		}
	}

	@Override
	protected void submitSafe(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submitSafe(state, ms, collector, camera);

		for (Piece piece : state.pieces) {
			// A fresh buffer per piece: drawing one consumes its transforms.
			SuperByteBuffer buffer = CachedBuffers.partial(piece.model(), state.blockState)
				.rotateCentered(piece.yRot(), Direction.UP)
				.rotateCentered(piece.xRot(), Direction.EAST)
				.rotateCentered(Mth.PI, Direction.UP)
				.translate(piece.tx(), piece.ty(), piece.tz());

			if (piece.shiftUV())
				buffer.shiftUV(AllSpriteShifts.FACTORY_PANEL_CONNECTIONS);
			if (piece.tinted())
				buffer.color(piece.color());
			buffer.light(piece.light());

			SuperBufferSubmit.submit(collector, ms, renderTypeFor(piece.pass()), buffer);
		}
	}

	private static RenderType renderTypeFor(Pass pass) {
		return switch (pass) {
			case TRANSLUCENT -> net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock();
			case CUTOUT -> net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
			case ADDITIVE -> RenderTypes.additive();
		};
	}

}
