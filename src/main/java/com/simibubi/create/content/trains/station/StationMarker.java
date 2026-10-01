package com.simibubi.create.content.trains.station;

import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.resources.RegistryOps;
import net.minecraft.network.chat.ComponentSerialization;
import java.util.List;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Codec;
import com.mojang.datafixers.util.Pair;
import com.google.gson.JsonParser;
import com.google.gson.JsonElement;
import com.simibubi.create.foundation.utility.ComponentJson;
import java.util.Objects;
import java.util.Optional;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllMapDecorationTypes;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.createmod.catnip.api.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.saveddata.maps.MapDecoration;

public class StationMarker {
	private final BlockPos source;
	private final BlockPos target;
	private final Component name;
	private final String id;

	public StationMarker(BlockPos source, BlockPos target, Component name) {
		this.source = source;
		this.target = target;
		this.name = name;
		id = "create:station-" + target.getX() + "," + target.getY() + "," + target.getZ();
	}

	/**
	 * A text component stored as a JSON string, as 1.21.1 map saves hold it. Parsed with the registry context
	 * of whatever ops it is decoded with (map data is read with registry-aware NBT ops).
	 */
	private static final Codec<Component> JSON_TEXT = new Codec<>() {
		@Override
		public <T> DataResult<Pair<Component, T>> decode(DynamicOps<T> ops, T input) {
			return ops.getStringValue(input)
				.flatMap(json -> {
					try {
						return ComponentSerialization.CODEC.parse(jsonOps(ops), JsonParser.parseString(json));
					} catch (RuntimeException e) {
						return DataResult.error(() -> "Invalid station name: " + e.getMessage());
					}
				})
				.map(name -> Pair.of(name, input));
		}

		@Override
		public <T> DataResult<T> encode(Component name, DynamicOps<T> ops, T prefix) {
			return ComponentSerialization.CODEC.encodeStart(jsonOps(ops), name)
				.map(json -> ops.createString(json.toString()));
		}

		private static DynamicOps<JsonElement> jsonOps(DynamicOps<?> ops) {
			return ops instanceof RegistryOps<?> registryOps ? registryOps.withParent(JsonOps.INSTANCE) : JsonOps.INSTANCE;
		}
	};

	public static final Codec<StationMarker> CODEC = RecordCodecBuilder.create(i -> i.group(
		BlockPos.CODEC.fieldOf("source").forGetter(StationMarker::getSource),
		BlockPos.CODEC.fieldOf("target").forGetter(StationMarker::getTarget),
		JSON_TEXT.optionalFieldOf("name", CommonComponents.EMPTY).forGetter(m -> m.name)
	).apply(i, StationMarker::new));

	private static final String MAP_DATA_KEY = "create:stations";

	/**
	 * PORT(26.1): map saved data is codec-based ({@code MapItemSavedData.CODEC}); the station list rides along as
	 * an extra {@code create:stations} field, in the same shape {@code MapItemSavedData#save} used to write.
	 */
	public static Codec<MapItemSavedData> withStationMarkers(Codec<MapItemSavedData> base) {
		Codec<List<StationMarker>> markers = CODEC.listOf();
		return Codec.of(new Encoder<>() {
			@Override
			public <T> DataResult<T> encode(MapItemSavedData data, DynamicOps<T> ops, T prefix) {
				DataResult<T> encoded = base.encode(data, ops, prefix);
				List<StationMarker> list = List.copyOf(((StationMapData) data).getStationMarkers());
				if (list.isEmpty())
					return encoded;
				return encoded.flatMap(map -> markers.encodeStart(ops, list)
					.flatMap(value -> ops.mergeToMap(map, ops.createString(MAP_DATA_KEY), value)));
			}
		}, new Decoder<>() {
			@Override
			public <T> DataResult<Pair<MapItemSavedData, T>> decode(DynamicOps<T> ops, T input) {
				return base.decode(ops, input)
					.map(result -> {
						ops.get(input, MAP_DATA_KEY)
							.flatMap(value -> markers.parse(ops, value))
							.ifSuccess(list -> list.forEach(((StationMapData) result.getFirst())::addStationMarker));
						return result;
					});
			}
		});
	}

	public static StationMarker load(CompoundTag tag, HolderLookup.Provider registries) {
		BlockPos source = NBTHelper.readBlockPos(tag, "source");
		BlockPos target = NBTHelper.readBlockPos(tag, "target");
		Component name = ComponentJson.fromJson(tag.getString("name"), registries);
		if (name == null) name = CommonComponents.EMPTY;

		return new StationMarker(source, target, name);
	}

	public static StationMarker fromWorld(BlockGetter level, BlockPos pos) {
		Optional<StationBlockEntity> stationOption = AllBlockEntityTypes.TRACK_STATION.get(level, pos);

		if (stationOption.isEmpty() || stationOption.get().getStation() == null)
			return null;

		String name = stationOption.get()
			.getStation().name;
		return new StationMarker(pos, BlockEntityBehaviour.get(stationOption.get(), TrackTargetingBehaviour.TYPE)
			.getPositionForMapMarker(), Component.literal(name));
	}

	public CompoundTag save(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.store("source", net.minecraft.core.BlockPos.CODEC, source);
		tag.store("target", net.minecraft.core.BlockPos.CODEC, target);
		tag.putString("name", ComponentJson.toJson(name, registries));

		return tag;
	}

	public BlockPos getSource() {
		return source;
	}

	public BlockPos getTarget() {
		return target;
	}

	public Component getName() {
		return name;
	}

	public String getId() {
		return id;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (o == null || getClass() != o.getClass()) return false;

		StationMarker that = (StationMarker) o;

		if (!target.equals(that.target)) return false;
		return name.equals(that.name);
	}

	@Override
	public int hashCode() {
		return Objects.hash(target, name);
	}

	public static MapDecoration createStationDecoration(byte x, byte y, Optional<Component> name) {
		return new MapDecoration(AllMapDecorationTypes.STATION_MAP_DECORATION, x, y, (byte) 0, name);
	}
}
