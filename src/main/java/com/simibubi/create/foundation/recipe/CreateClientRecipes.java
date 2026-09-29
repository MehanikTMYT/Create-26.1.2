package com.simibubi.create.foundation.recipe;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

/** PORT(26.1): stores the recipes NeoForge syncs to the client (requested in {@link CreateRecipes}). */
@EventBusSubscriber(Dist.CLIENT)
public final class CreateClientRecipes {

	private CreateClientRecipes() {
	}

	@SubscribeEvent
	public static void onRecipesReceived(RecipesReceivedEvent event) {
		CreateRecipes.setClientRecipes(event.getRecipeMap());
	}
}
