package com.simibubi.create.content.equipment.clipboard;

import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.data.models.model.ItemModelUtils;
import java.util.List;
import java.util.ArrayList;
import com.simibubi.create.foundation.data.CreateItemModelProvider;
import org.jetbrains.annotations.NotNull;

import com.mojang.serialization.Codec;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.Create;
import com.tterrag.registrate.providers.DataGenContext;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.api.data.codec.stream.CatnipStreamCodecBuilders;
import net.createmod.catnip.api.lang.Lang;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.tterrag.registrate.providers.generators.ItemModelBuilder;
import com.tterrag.registrate.providers.generators.ModelFile.UncheckedModelFile;

public class ClipboardOverrides {

	public enum ClipboardType implements StringRepresentable {
		EMPTY("empty_clipboard"), WRITTEN("clipboard"), EDITING("clipboard_and_quill");

		public static final Codec<ClipboardType> CODEC = StringRepresentable.fromValues(ClipboardType::values);
		public static final StreamCodec<ByteBuf, ClipboardType> STREAM_CODEC = CatnipStreamCodecBuilders.ofEnum(ClipboardType.class);

		public final String file;
		public static Identifier ID = Create.asResource("clipboard_type");

		ClipboardType(String file) {
			this.file = file;
		}

		@Override
		public @NotNull String getSerializedName() {
			return Lang.asId(name());
		}
	}

	/**
	 * Flat models per clipboard type, selected by {@link ClipboardTypeProperty}.
	 *
	 * <p>PORT(26.1): item model overrides with numeric predicates are gone; the client item definition holds a
	 * {@code minecraft:select} on {@code create:clipboard_type}. The per-type models keep their 1.21.1 names
	 * ({@code <item>_<ordinal>}) and textures; the plain item model is the fallback, as it was.
	 */
	public static void addOverrideModels(DataGenContext<Item, ClipboardBlockItem> c, CreateItemModelProvider p) {
		p.generated(c::get);
		List<SelectItemModel.SwitchCase<ClipboardType>> cases = new ArrayList<>();
		for (ClipboardType type : ClipboardType.values()) {
			String name = c.getName() + "_" + type.ordinal();
			p.getBuilder(name)
				.parent(new UncheckedModelFile("item/generated"))
				.texture("layer0", Create.asResource("item/" + type.file));
			cases.add(ItemModelUtils.when(type, ItemModelUtils.plainModel(p.modLoc("item/" + name))));
		}
		p.itemModelOutput.accept(c.get(), ItemModelUtils.select(ClipboardTypeProperty.INSTANCE,
			ItemModelUtils.plainModel(p.modLoc("item/" + c.getName())), cases));
	}

}
