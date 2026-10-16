package com.simibubi.create.content.equipment.armor;

import com.simibubi.create.foundation.utility.CreateClientAccess;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.client.DeltaTracker;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.mixin.accessor.GuiAccessor;

import net.createmod.catnip.api.animation.LerpedFloat;
import net.createmod.catnip.api.animation.LerpedFloat.Chaser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Also carries the cardboard helmet's armor textures: an item has exactly one client extension. */
public class CardboardArmorStealthOverlay implements IClientItemExtensions {

	private static final Identifier PACKAGE_BLUR_LOCATION = Create.asResource("textures/misc/package_blur.png");

	private static LerpedFloat opacity = LerpedFloat.linear()
		.startWithValue(0)
		.chase(0, 0.25f, Chaser.EXP);

	public static void clientTick() {
		Player player = CreateClientAccess.player();
		if (player == null)
			return;

		opacity.tickChaser();
		opacity.updateChaseTarget(CardboardArmorHandler.testForStealth(player) ? 1 : 0);
	}

	@Override
	public Identifier getArmorTexture(ItemStack stack, net.minecraft.client.resources.model.EquipmentClientInfo.LayerType type,
		net.minecraft.client.resources.model.EquipmentClientInfo.Layer layer, Identifier _default) {
		return new BaseArmorItem.ArmorTextures().getArmorTexture(stack, type, layer, _default);
	}

	// PORT(26.1): the helmet overlay hook became renderFirstPersonOverlay (called for an equippable item in its own
	// slot, first person only, like the old helmet hook). The blur is drawn with the real Gui's texture overlay
	// instead of a Gui instance constructed only to reach that private method.
	@Override
	public void renderFirstPersonOverlay(ItemStack stack, EquipmentSlot equipmentSlot, Player player,
		GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		float value = opacity.getValue(deltaTracker.getGameTimeDeltaPartialTick(false));
		if (value == 0)
			return;
		((GuiAccessor) Minecraft.getInstance().gui).create$renderTextureOverlay(graphics, PACKAGE_BLUR_LOCATION, value);
	}

}
