package com.simibubi.create.foundation.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.SpawnData;

// PORT(26.1): both fields went private with no getters; the blaze burner reads which mobs a spawner holds.
@Mixin(BaseSpawner.class)
public interface BaseSpawnerAccessor {
	@Accessor("spawnPotentials")
	WeightedList<SpawnData> create$getSpawnPotentials();

	@Accessor("nextSpawnData")
	SpawnData create$getNextSpawnData();
}
