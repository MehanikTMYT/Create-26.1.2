package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.Create;
import com.simibubi.create.content.equipment.armor.AllArmorMaterials;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

/**
 * Cardboard armor uses its own trim textures ({@code create:trims/models/armor/card_<pattern>[_leggings]_<color>}).
 *
 * <p>PORT(26.1): {@code ArmorTrim#innerTexture/outerTexture(Holder<ArmorMaterial>)} became a single
 * {@link ArmorTrim#layerAssetId(String, ResourceKey)} keyed by the equipment asset, with the leggings layer named by
 * the prefix. The texture names are unchanged; the color suffix now comes from the trim material's per-asset group,
 * which is also where the old palette override lived.
 */
@Mixin(ArmorTrim.class)
public abstract class ArmorTrimMixin {

	@Inject(method = "layerAssetId", at = @At("HEAD"), cancellable = true)
	private void create$swapTexturesForCardboardTrims(String layerAssetPrefix, ResourceKey<EquipmentAsset> equipmentAsset,
		CallbackInfoReturnable<Identifier> cir) {
		if (!equipmentAsset.equals(AllArmorMaterials.CARDBOARD.assetId()))
			return;
		ArmorTrim self = (ArmorTrim) (Object) this;
		String patternPath = self.pattern()
			.value()
			.assetId()
			.getPath();
		String colorSuffix = self.material()
			.value()
			.assets()
			.assetId(equipmentAsset)
			.suffix();
		boolean leggings = layerAssetPrefix.endsWith("leggings");
		cir.setReturnValue(Create.asResource(
			"trims/models/armor/card_" + patternPath + (leggings ? "_leggings_" : "_") + colorSuffix));
	}
}
