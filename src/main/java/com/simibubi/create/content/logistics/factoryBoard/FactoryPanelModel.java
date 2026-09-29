package com.simibubi.create.content.logistics.factoryBoard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelState;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelType;
import com.simibubi.create.foundation.model.BakedQuadHelper;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.math.VecHelper;
import net.createmod.ponder.api.client.level.PonderLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * A factory gauge board: the backing plate, plus one panel per occupied slot.
 *
 * <p>The panels are placed by transforming a partial model's quads, which is unchanged - same
 * offsets, same rotation order, same recomputed facing. What changed is the shape of a quad: the
 * facing and the shade flag used to be constructor arguments next to a vertex array, and are now a
 * record component and a material property respectively.
 *
 * <p>The whole model is reported as direction-less, as it was before: the board hangs on a wall and
 * must not be face-culled against it.
 */
public class FactoryPanelModel extends DelegateBlockStateModel {

	public FactoryPanelModel(BlockStateModel originalModel) {
		super(originalModel);
	}

	@Override
	public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
		List<BlockStateModelPart> parts) {
		FactoryPanelModelData data = gather(level, pos);
		if (data == null)
			return;

		List<BlockStateModelPart> collected = new ArrayList<>();
		delegate.collectParts(level, pos, state, random, collected);

		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : collected)
			quads.addAll(part.getQuads(null));

		for (PanelSlot panelSlot : PanelSlot.values())
			if (data.states.containsKey(panelSlot))
				addPanel(quads, state, panelSlot, data.type, data.states.get(panelSlot), level, pos, random,
					data.ponder);

		BlockStateModelPart template = collected.isEmpty() ? null : collected.get(0);
		parts.add(new PanelPart(template, quads));
	}

	@Nullable
	private FactoryPanelModelData gather(BlockAndTintGetter world, BlockPos pos) {
		FactoryPanelModelData data = new FactoryPanelModelData();
		for (PanelSlot slot : PanelSlot.values()) {
			FactoryPanelBehaviour behaviour = FactoryPanelBehaviour.at(world, new FactoryPanelPosition(pos, slot));
			if (behaviour == null)
				continue;
			data.states.put(slot, behaviour.count == 0 ? PanelState.PASSIVE : PanelState.ACTIVE);
			data.type = behaviour.panelBE().restocker ? PanelType.PACKAGER : PanelType.NETWORK;
		}
		data.ponder = world instanceof PonderLevel;
		return data;
	}

	public void addPanel(List<BakedQuad> quads, BlockState state, PanelSlot slot, PanelType type, PanelState panelState,
		BlockAndTintGetter level, BlockPos pos, RandomSource random, boolean ponder) {
		PartialModel factoryPanel = panelState == PanelState.PASSIVE
			? type == PanelType.NETWORK ? AllPartialModels.FACTORY_PANEL : AllPartialModels.FACTORY_PANEL_RESTOCKER
			: type == PanelType.NETWORK ? AllPartialModels.FACTORY_PANEL_WITH_BULB
				: AllPartialModels.FACTORY_PANEL_RESTOCKER_WITH_BULB;

		List<BlockStateModelPart> panelParts = new ArrayList<>();
		factoryPanel.get()
			.collectParts(level, pos, state, random, panelParts);

		float xRot = Mth.RAD_TO_DEG * FactoryPanelBlock.getXRot(state);
		float yRot = Mth.RAD_TO_DEG * FactoryPanelBlock.getYRot(state);

		for (BlockStateModelPart part : panelParts)
			for (BakedQuad bakedQuad : part.getQuads(null))
				quads.add(transform(bakedQuad, slot, xRot, yRot, ponder));
	}

	private static BakedQuad transform(BakedQuad bakedQuad, PanelSlot slot, float xRot, float yRot, boolean ponder) {
		Vec3 quadNormal = Vec3.atLowerCornerOf(bakedQuad.direction()
			.getUnitVec3i());
		quadNormal = VecHelper.rotate(quadNormal, 180, Axis.Y);
		quadNormal = VecHelper.rotate(quadNormal, xRot + 90, Axis.X);
		quadNormal = VecHelper.rotate(quadNormal, yRot, Axis.Y);

		BakedQuad moved = BakedQuadHelper.withGeometry(bakedQuad, place(bakedQuad, 0, slot, xRot, yRot),
			place(bakedQuad, 1, slot, xRot, yRot), place(bakedQuad, 2, slot, xRot, yRot),
			place(bakedQuad, 3, slot, xRot, yRot), bakedQuad.packedUV0(), bakedQuad.packedUV1(),
			bakedQuad.packedUV2(), bakedQuad.packedUV3());

		// The old code wrote a straight-up normal on every vertex before rebuilding the quad.
		Vec3 up = new Vec3(0, 1, 0);
		moved = BakedQuadHelper.withNormals(moved, up, up, up, up);

		// fromDelta is gone. getNearest performs the same test on an axis-aligned vector - exactly one
		// component is non-zero here - and takes an explicit answer for the degenerate case, where
		// fromDelta returned null. UP is what vanilla's own face bakery substitutes for a missing facing.
		Direction newNormal = Direction.getNearest((int) Math.round(quadNormal.x), (int) Math.round(quadNormal.y),
			(int) Math.round(quadNormal.z), Direction.UP);
		return BakedQuadHelper.withDirectionAndShade(moved, newNormal,
			!ponder && bakedQuad.materialInfo()
				.shade());
	}

	private static org.joml.Vector3fc place(BakedQuad quad, int vertex, PanelSlot slot, float xRot, float yRot) {
		Vec3 v = BakedQuadHelper.getXYZ(quad, vertex);
		v = v.add(slot.xOffset * .5, 0, slot.yOffset * .5);
		v = VecHelper.rotateCentered(v, 180, Axis.Y);
		v = VecHelper.rotateCentered(v, xRot + 90, Axis.X);
		v = VecHelper.rotateCentered(v, yRot, Axis.Y);
		return BakedQuadHelper.vec(v);
	}

	/** Everything the board draws, in the direction-less bucket. */
	private record PanelPart(@Nullable BlockStateModelPart template, List<BakedQuad> quads)
		implements BlockStateModelPart {

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			return direction == null ? quads : List.of();
		}

		@Override
		@SuppressWarnings("deprecation")
		public boolean useAmbientOcclusion() {
			return template == null || template.useAmbientOcclusion();
		}

		@Override
		public Material.Baked particleMaterial() {
			return template.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return template == null ? 0 : template.materialFlags();
		}
	}

	private static class FactoryPanelModelData {
		public PanelType type;
		public EnumMap<PanelSlot, PanelState> states = new EnumMap<>(PanelSlot.class);
		private boolean ponder;
	}

}
