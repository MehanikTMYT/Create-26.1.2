package com.simibubi.create.compat.recipeViewerCommon.category;

import com.simibubi.create.foundation.gui.render.GuiScene;
import com.simibubi.create.compat.recipeViewerCommon.category.animations.AnimatedKinetics;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import net.createmod.catnip.api.client.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.level.material.Fluids;

public class FanBlastingCategory extends ProcessingViaFanCategory<AbstractCookingRecipe> {

	public FanBlastingCategory(Info<AbstractCookingRecipe> info) {
		super(info);
	}

	@Override
	protected AllGuiTextures getBlockShadow() {
		return AllGuiTextures.JEI_LIGHT;
	}

	@Override
	protected void renderAttachedBlock(GuiScene scene) {
		scene.fluid(Fluids.LAVA)
			.scale(SCALE)
			.atLocal(0, 0, 2)
			.add();
	}

}
