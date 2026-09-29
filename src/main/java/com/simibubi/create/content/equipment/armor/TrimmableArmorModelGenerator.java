package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.foundation.data.CreateItemModelProvider;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Map;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.mixin.accessor.ItemModelGeneratorsAccessor;
import com.tterrag.registrate.providers.DataGenContext;

import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;

import com.tterrag.registrate.providers.generators.ItemModelBuilder;
import com.tterrag.registrate.providers.generators.ModelBuilder;

public class TrimmableArmorModelGenerator {
	public static final VarHandle TEXTURES_HANDLE;

	static {
		try {
			MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(ModelBuilder.class, MethodHandles.lookup());
			TEXTURES_HANDLE = lookup.findVarHandle(ModelBuilder.class, "textures", Map.class);
		} catch (IllegalAccessException | NoSuchFieldException e) {
			throw new RuntimeException(e);
		}
	}

	public static <T extends ArmorItem> void generate(DataGenContext<Item, T> c, CreateItemModelProvider p) {
		T item = c.get();
		ItemModelBuilder builder = p.generated(c);
		for (ItemModelGenerators.TrimModelData data : ItemModelGeneratorsAccessor.create$getGENERATED_TRIM_MODELS()) {
			Identifier modelLoc = ModelLocationUtils.getModelLocation(item);
			Identifier textureLoc = TextureMapping.getItemTexture(item);
			String trimId = data.name(item.getMaterial());
			Identifier trimModelLoc = modelLoc.withSuffix("_" + trimId + "_trim");
			Identifier trimLoc =
				Identifier.withDefaultNamespace("trims/items/" + item.getType().getName() + "_trim_" + trimId);
			String parent = "item/generated";
			if (item.getMaterial() == AllArmorMaterials.CARDBOARD) {
				trimLoc = Create.asResource("trims/items/card_" + item.getType().getName() + "_trim_" + trimId);
			}
			ItemModelBuilder itemModel = p.withExistingParent(trimModelLoc.getPath(), parent)
				.texture("layer0", textureLoc);
			Map<String, String> textures = (Map<String, String>) TEXTURES_HANDLE.get(itemModel);
			textures.put("layer1", trimLoc.toString());
			builder.override()
				.predicate(ItemModelGenerators.TRIM_TYPE_PREDICATE_ID, data.itemModelIndex())
				.model(CreateItemModelProvider.of(itemModel))
				.end();
		}
	}
}
