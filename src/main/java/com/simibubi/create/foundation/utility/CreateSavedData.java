package com.simibubi.create.foundation.utility;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.simibubi.create.Create;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Create's world-global saved data on 26.1's {@link SavedDataType}.
 *
 * <p>PORT(26.1): {@code SavedData.Factory} (constructor + {@code load(CompoundTag, Provider)} + {@code save}) became a
 * codec-based {@link SavedDataType}, and data files moved from {@code data/<name>.dat} to
 * {@code data/<namespace>/<path>.dat}. Create's saved data is still built as compound tags, so the codec here is
 * {@code CompoundTag.CODEC} mapped through the existing load/save functions (the file still wraps it in a
 * {@code data} tag, as before). {@link #computeIfAbsent} moves a pre-26.1 file into the new location once, so
 * existing worlds keep their trains and logistics networks.
 */
public final class CreateSavedData {

	private CreateSavedData() {
	}

	public static <T extends SavedData> SavedDataType<T> type(String name, Supplier<T> constructor,
		BiFunction<CompoundTag, HolderLookup.Provider, T> load, BiFunction<T, HolderLookup.Provider, CompoundTag> save) {
		return new SavedDataType<>(Create.asResource(name), level -> constructor.get(), level -> {
			HolderLookup.Provider registries = registries(level);
			return CompoundTag.CODEC.xmap(tag -> load.apply(tag, registries), data -> save.apply(data, registries));
		});
	}

	/** Overworld-global data, migrating a pre-26.1 {@code data/<path>.dat} first. */
	public static <T extends SavedData> T computeIfAbsent(MinecraftServer server, SavedDataType<T> type) {
		migrateLegacyFile(server, type);
		return server.overworld()
			.getDataStorage()
			.computeIfAbsent(type);
	}

	private static void migrateLegacyFile(MinecraftServer server, SavedDataType<?> type) {
		Path dataFolder = server.getWorldPath(LevelResource.ROOT)
			.resolve("data");
		Path legacy = dataFolder.resolve(type.id()
			.getPath() + ".dat");
		Path current = type.id()
			.withSuffix(".dat")
			.resolveAgainst(dataFolder);
		if (!Files.isRegularFile(legacy) || Files.exists(current))
			return;
		try {
			Files.createDirectories(current.getParent());
			Files.move(legacy, current);
			Create.LOGGER.info("Moved legacy saved data {} to {}", legacy, current);
		} catch (IOException e) {
			Create.LOGGER.error("Could not move legacy saved data {} to {}", legacy, current, e);
		}
	}

	private static HolderLookup.Provider registries(ServerLevel level) {
		if (level != null)
			return level.registryAccess();
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server != null ? server.registryAccess() : RegistryAccess.EMPTY;
	}
}
