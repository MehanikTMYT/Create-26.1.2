package com.simibubi.create.foundation.utility;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.createmod.catnip.api.math.BlockFace;
import net.createmod.catnip.api.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * The parts of Catnip's {@code NBTHelper} that Catnip 26.1 removed but Create's save formats still use.
 *
 * <p>PORT(26.1): same tag layouts as the 1.21.1 Catnip implementation, so existing worlds keep loading. Item
 * stacks go through {@link NbtStacks}, the port's single place for optional-stack encoding.
 */
public final class CreateNBTHelper {

	private CreateNBTHelper() {
	}

	public static ListTag writeItemList(Iterable<ItemStack> stacks, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (ItemStack stack : stacks)
			list.add(NbtStacks.writeOptional(registries, stack));
		return list;
	}

	public static List<ItemStack> readItemList(ListTag stacks, HolderLookup.Provider registries) {
		List<ItemStack> list = new ArrayList<>();
		for (int i = 0; i < stacks.size(); i++)
			list.add(NbtStacks.readOptional(registries, stacks.getCompoundOrEmpty(i)));
		return list;
	}

	public static ListTag writeAABB(AABB bb) {
		ListTag tag = new ListTag();
		tag.add(FloatTag.valueOf((float) bb.minX));
		tag.add(FloatTag.valueOf((float) bb.minY));
		tag.add(FloatTag.valueOf((float) bb.minZ));
		tag.add(FloatTag.valueOf((float) bb.maxX));
		tag.add(FloatTag.valueOf((float) bb.maxY));
		tag.add(FloatTag.valueOf((float) bb.maxZ));
		return tag;
	}

	public static @Nullable AABB readAABB(ListTag tag) {
		if (tag.isEmpty())
			return null;
		return new AABB(tag.getFloatOr(0, 0), tag.getFloatOr(1, 0), tag.getFloatOr(2, 0), tag.getFloatOr(3, 0),
			tag.getFloatOr(4, 0), tag.getFloatOr(5, 0));
	}

	public static void writeResourceLocation(CompoundTag nbt, String key, Identifier location) {
		nbt.putString(key, location.toString());
	}

	public static Identifier readResourceLocation(CompoundTag nbt, String key) {
		return Identifier.parse(nbt.getStringOr(key, ""));
	}

	/** Catnip 1.21.1 {@code BlockFace#serializeNBT}: {@code {Pos: [x,y,z], Face: "NAME"}}. */
	public static CompoundTag writeBlockFace(BlockFace face) {
		CompoundTag tag = new CompoundTag();
		tag.store("Pos", BlockPos.CODEC, face.getPos());
		tag.putString("Face", face.getFace()
			.name());
		return tag;
	}

	/** Catnip 1.21.1 {@code BlockFace.fromNBT}. An unknown face name falls back to the first direction. */
	public static BlockFace readBlockFace(CompoundTag tag) {
		String name = tag.getStringOr("Face", "");
		Direction face = Direction.values()[0];
		for (Direction direction : Direction.values())
			if (direction.name()
				.equals(name))
				face = direction;
		return new BlockFace(NBTHelper.readBlockPos(tag, "Pos"), face);
	}
}
