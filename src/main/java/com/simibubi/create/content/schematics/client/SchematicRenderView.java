package com.simibubi.create.content.schematics.client;

import org.jspecify.annotations.Nullable;

import net.createmod.catnip.api.level.wrapper.SchematicLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

import net.neoforged.neoforge.model.data.ModelData;

/**
 * A schematic seen as something the block renderer can draw from.
 *
 * <p>{@code BlockAndTintGetter} is the view 26.1 hands to model baking and tessellation, and it is
 * client-only - {@code Level} no longer implements it, so a {@link SchematicLevel} is not one. Ponder
 * solved the same problem by implementing the interface on its own level subclass; Create does not
 * own {@code SchematicLevel}, so it wraps one instead.
 *
 * <p>Tint and cardinal lighting come from the real level behind the schematic, because that is where
 * biome colours and the dimension's lighting live; a schematic has neither of its own. Everything
 * else is the schematic's own answer, which is the point of rendering it.
 *
 * <p>The model data override is not incidental. Before 26.1 the schematic renderer looked model data
 * up per block and passed it into {@code tesselateBlock}; there is no such argument any more, and a
 * model asks the level for it instead. Without this, every model that varies by block entity - belts,
 * tanks, pipes - would draw its default shape in a schematic preview.
 */
public record SchematicRenderView(SchematicLevel schematic) implements BlockAndTintGetter {

	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		return schematic.getBlockEntity(pos);
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		return schematic.getBlockState(pos);
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return schematic.getFluidState(pos);
	}

	@Override
	public int getHeight() {
		return schematic.getHeight();
	}

	@Override
	public int getMinY() {
		return schematic.getMinY();
	}

	@Override
	public LevelLightEngine getLightEngine() {
		return schematic.getLightEngine();
	}

	@Override
	public ModelData getModelData(BlockPos pos) {
		BlockEntity blockEntity = schematic.getBlockEntity(pos);
		return blockEntity == null ? ModelData.EMPTY : blockEntity.getModelData();
	}

	@Override
	public CardinalLighting cardinalLighting() {
		return realLevel() instanceof BlockAndTintGetter view ? view.cardinalLighting() : CardinalLighting.DEFAULT;
	}

	@Override
	public int getBlockTint(BlockPos pos, ColorResolver color) {
		return realLevel() instanceof BlockAndTintGetter view ? view.getBlockTint(pos, color) : 0xFFFFFFFF;
	}

	private Level realLevel() {
		return schematic.getLevel();
	}

}
