package com.simibubi.create.foundation.utility;

import com.simibubi.create.foundation.utility.ComponentJson;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;

/**
 * PORT(26.1): {@code Component.Serializer} was removed; components are (de)serialized through
 * {@link ComponentSerialization#CODEC}. Create stores component JSON strings in NBT (train names, custom texts,
 * display boards), so the string format is kept identical: the codec's JSON, printed without HTML escaping,
 * exactly as the old serializer did.
 */
public final class ComponentJson {

	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private ComponentJson() {
	}

	public static String toJson(Component component, HolderLookup.Provider registries) {
		JsonElement json = ComponentSerialization.CODEC
			.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), component)
			.getOrThrow(JsonParseException::new);
		return GSON.toJson(json);
	}

	/**
	 * Parses component JSON. Returns {@code null} for missing, blank or malformed input: this reads save data, and
	 * one unreadable name must not abort loading the object carrying it.
	 */
	public static @Nullable MutableComponent fromJson(@Nullable String json, HolderLookup.Provider registries) {
		if (json == null || json.isBlank())
			return null;
		try {
			JsonElement element = JsonParser.parseString(json);
			return ComponentSerialization.CODEC
				.parse(registries.createSerializationContext(JsonOps.INSTANCE), element)
				.result()
				.map(Component::copy)
				.orElse(null);
		} catch (JsonParseException e) {
			return null;
		}
	}

	/** Overload for 26.1's {@code CompoundTag#getString}, which returns an {@code Optional}. */
	public static @Nullable MutableComponent fromJson(Optional<String> json, HolderLookup.Provider registries) {
		return fromJson(json.orElse(null), registries);
	}
}
