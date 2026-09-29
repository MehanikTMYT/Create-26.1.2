package com.simibubi.create.content.equipment.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class CardboardSwordItemRenderer extends CustomRenderedItemModelRenderer {

	protected static final PartialModel HELD = PartialModel.of(Create.asResource("item/cardboard_sword/item_in_hand"));

	/**
	 * In the inventory the sword is its flat icon; everywhere else it is the in-hand model instead.
	 * Since one of the two replaces the other, the ordinary model must not be drawn underneath.
	 */
	@Override
	public boolean rendersOriginalModel(ItemDisplayContext displayContext) {
		return displayContext == ItemDisplayContext.GUI;
	}

	@Override
	protected void render(ItemStack stack, ItemDisplayContext displayContext, PartialItemModelRenderer renderer,
		PoseStack ms, int light, int overlay) {
		if (displayContext != ItemDisplayContext.GUI)
			renderer.render(HELD, light);
	}

}
