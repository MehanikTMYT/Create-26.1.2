package com.simibubi.create.foundation.item.render;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.extendoGrip.ExtendoGripItemRenderer;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItemRenderer;
import com.simibubi.create.content.equipment.sandPaper.SandPaperItemRenderer;
import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItemRenderer;
import com.simibubi.create.content.equipment.tool.CardboardSwordItemRenderer;
import com.simibubi.create.content.equipment.wrench.WrenchItemRenderer;
import com.simibubi.create.content.equipment.zapper.terrainzapper.WorldshaperItemRenderer;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerItemRenderer;

import net.minecraft.world.item.Item;

/**
 * The items Create draws in code, and what draws them.
 *
 * <p>Each item used to name its own renderer from {@code Item#initializeClient}, handing NeoForge an
 * {@code IClientItemExtensions} whose {@code getCustomRenderer} returned it. 26.1 removed both the
 * hook and the method, so the association lives here instead and is read once, when the models are
 * baked, by {@link com.simibubi.create.foundation.model.ModelSwapper}.
 *
 * <p>Registering centrally rather than per item is forced by that removal, not chosen: there is no
 * longer a per-item client callback to register from.
 */
public class CustomRenderedItems {

	private static final Map<Item, CustomRenderedItemModelRenderer> RENDERERS = new IdentityHashMap<>();

	public static void register(Item item, CustomRenderedItemModelRenderer renderer) {
		RENDERERS.put(item, renderer);
	}

	public static void forEach(BiConsumer<Item, CustomRenderedItemModelRenderer> consumer) {
		RENDERERS.forEach(consumer);
	}

	/** Called from client setup, once the item registry is populated. */
	public static void init() {
		register(AllItems.SAND_PAPER.get(), new SandPaperItemRenderer());
		register(AllItems.RED_SAND_PAPER.get(), new SandPaperItemRenderer());
		register(AllItems.WRENCH.get(), new WrenchItemRenderer());
		register(AllItems.EXTENDO_GRIP.get(), new ExtendoGripItemRenderer());
		register(AllItems.POTATO_CANNON.get(), new PotatoCannonItemRenderer());
		register(AllItems.WAND_OF_SYMMETRY.get(), new SymmetryWandItemRenderer());
		register(AllItems.WORLDSHAPER.get(), new WorldshaperItemRenderer());
		register(AllItems.LINKED_CONTROLLER.get(), new LinkedControllerItemRenderer());
		register(AllItems.CARDBOARD_SWORD.get(), new CardboardSwordItemRenderer());
	}

}
