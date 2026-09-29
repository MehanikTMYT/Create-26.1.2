package com.simibubi.create.content.contraptions.render;

import org.jspecify.annotations.Nullable;

import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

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
 * A contraption's render world seen as something the block renderer can draw from.
 *
 * <p>{@code BlockAndTintGetter} is the view 26.1 hands to model baking and tessellation, and it is
 * client-only - {@code Level} no longer implements it, so {@link VirtualRenderWorld} is not one
 * despite extending {@code Level}. Same problem {@code SchematicRenderView} solved for schematic
 * previews, solved the same way here: wrap rather than retrofit the interface onto a class this
 * renderer isn't the only user of.
 *
 * <p>Tint and cardinal lighting delegate to the real level the contraption is floating in, the same
 * one {@link VirtualRenderWorld#getBiome(BlockPos)} already offsets into - a contraption's blocks
 * don't carry biome data of their own, so there is nothing else correct to read here.
 */
public record ContraptionRenderView(VirtualRenderWorld renderWorld) implements BlockAndTintGetter {

	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		return renderWorld.getBlockEntity(pos);
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		return renderWorld.getBlockState(pos);
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return renderWorld.getFluidState(pos);
	}

	@Override
	public int getHeight() {
		return renderWorld.getHeight();
	}

	@Override
	public int getMinY() {
		return renderWorld.getMinY();
	}

	@Override
	public LevelLightEngine getLightEngine() {
		return renderWorld.getLightEngine();
	}

	@Override
	public ModelData getModelData(BlockPos pos) {
		return renderWorld.getModelData(pos);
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
		return renderWorld.getRealLevel();
	}

}
