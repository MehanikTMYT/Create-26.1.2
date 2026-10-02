package com.simibubi.create.compat.emi;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.compat.recipeViewerCommon.category.CreateRecipeCategory;
import com.simibubi.create.compat.recipeViewerCommon.layout.GuiDrawable;
import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeLayoutBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.RecipeSlotBuilder;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRenderer;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotRole;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotTooltip;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotTooltipCallback;
import com.simibubi.create.compat.recipeViewerCommon.layout.SlotView;

import dev.emi.emi.api.neoforge.NeoForgeEmiIngredient;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTooltipComponents;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * One recipe of a {@link CreateRecipeCategory}, shown by EMI. The category lays out its slots once (EMI needs the
 * inputs and outputs for its index); the widgets replay that layout: the category's own drawing first, then the slot
 * frames, then the slots, and last the category's area tooltips (EMI shows the first widget under the mouse that has
 * a tooltip, so slots win).
 */
public class CreateEmiRecipe<T extends Recipe<?>> implements EmiRecipe {

	private final EmiRecipeCategory emiCategory;
	private final CreateRecipeCategory<T> category;
	private final RecipeHolder<T> holder;
	private final Identifier id;

	private final List<SlotSpec> slots = new ArrayList<>();
	private final List<EmiIngredient> inputs = new ArrayList<>();
	private final List<EmiIngredient> catalysts = new ArrayList<>();
	private final List<EmiStack> outputs = new ArrayList<>();

	/**
	 * @param ownRecipe whether the recipe is shown under its own id: a recipe of one of Create's types, as loaded.
	 *                  Recipes shown again by an automation category (crafting in the mechanical crafter, smelting by
	 *                  fan, converted or generated recipes) get EMI's synthetic id form instead, so ids stay unique.
	 */
	public CreateEmiRecipe(EmiRecipeCategory emiCategory, CreateRecipeCategory<T> category, RecipeHolder<T> holder,
						   boolean ownRecipe) {
		this.emiCategory = emiCategory;
		this.category = category;
		this.holder = holder;
		Identifier recipeId = holder.id()
			.identifier();
		this.id = ownRecipe ? recipeId : category.getId()
			.withPath("/" + category.getId()
				.getPath() + "/" + recipeId.getNamespace() + "/" + recipeId.getPath());

		Layout layout = new Layout();
		category.setRecipe(layout, holder);
		for (SlotSpec slot : slots) {
			EmiIngredient ingredient = slot.ingredient();
			if (ingredient.isEmpty())
				continue;
			switch (slot.role) {
				case INPUT -> inputs.add(ingredient);
				case OUTPUT -> outputs.addAll(ingredient.getEmiStacks());
				case CRAFTING_STATION -> catalysts.add(ingredient);
				case RENDER_ONLY -> {}
			}
		}
		slots.removeIf(slot -> slot.invisible);
	}

	@Override
	public EmiRecipeCategory getCategory() {
		return emiCategory;
	}

	@Override
	public @Nullable Identifier getId() {
		return id;
	}

	@Override
	public List<EmiIngredient> getInputs() {
		return inputs;
	}

	@Override
	public List<EmiIngredient> getCatalysts() {
		return catalysts;
	}

	@Override
	public List<EmiStack> getOutputs() {
		return outputs;
	}

	@Override
	public int getDisplayWidth() {
		return category.getWidth();
	}

	@Override
	public int getDisplayHeight() {
		return category.getHeight();
	}

	@Override
	public @Nullable RecipeHolder<?> getBackingRecipe() {
		return holder;
	}

	@Override
	public void addWidgets(WidgetHolder widgets) {
		int width = getDisplayWidth();
		int height = getDisplayHeight();
		widgets.addDrawable(0, 0, width, height, (graphics, mouseX, mouseY, delta) -> category.draw(holder, graphics, mouseX, mouseY));

		for (SlotSpec slot : slots) {
			if (slot.background == null)
				continue;
			GuiDrawable background = slot.background;
			widgets.addDrawable(slot.x + slot.backgroundX, slot.y + slot.backgroundY, background.getWidth(),
				background.getHeight(), (graphics, mouseX, mouseY, delta) -> background.draw(graphics, 0, 0));
		}

		for (SlotSpec slot : slots) {
			SlotWidget widget = widgets.add(new CreateSlotWidget(slot));
			widget.drawBack(false);
			if (slot.role == SlotRole.OUTPUT)
				widget.recipeContext(this);
			if (slot.role == SlotRole.CRAFTING_STATION)
				widget.catalyst(true);
		}

		widgets.addTooltip((mouseX, mouseY) -> category.getTooltip(holder, mouseX, mouseY)
			.stream()
			.map(EmiTooltipComponents::of)
			.toList(), 0, 0, width, height);
	}

	private class Layout implements RecipeLayoutBuilder {
		@Override
		public RecipeSlotBuilder addSlot(SlotRole role, int x, int y) {
			SlotSpec slot = new SlotSpec(role, x, y, false);
			slots.add(slot);
			return slot;
		}

		@Override
		public RecipeSlotBuilder addInvisibleIngredients(SlotRole role) {
			SlotSpec slot = new SlotSpec(role, 0, 0, true);
			slots.add(slot);
			return slot;
		}
	}

	private static final class SlotSpec implements RecipeSlotBuilder {
		private final SlotRole role;
		private final int x, y;
		private final boolean invisible;
		private final List<EmiIngredient> contents = new ArrayList<>();
		private final List<SlotTooltipCallback> tooltipCallbacks = new ArrayList<>();
		private @Nullable GuiDrawable background;
		private int backgroundX, backgroundY;
		private @Nullable SlotRenderer renderer;
		private @Nullable EmiIngredient ingredient;

		SlotSpec(SlotRole role, int x, int y, boolean invisible) {
			this.role = role;
			this.x = x;
			this.y = y;
			this.invisible = invisible;
		}

		EmiIngredient ingredient() {
			if (ingredient == null)
				ingredient = contents.size() == 1 ? contents.getFirst() : EmiIngredient.of(contents);
			return ingredient;
		}

		private RecipeSlotBuilder add(EmiIngredient ingredient) {
			contents.add(ingredient);
			this.ingredient = null;
			return this;
		}

		@Override
		public RecipeSlotBuilder setBackground(GuiDrawable background, int xOffset, int yOffset) {
			this.background = background;
			this.backgroundX = xOffset;
			this.backgroundY = yOffset;
			return this;
		}

		@Override
		public RecipeSlotBuilder addIngredients(Ingredient ingredient) {
			return add(EmiIngredient.of(ingredient));
		}

		@Override
		public RecipeSlotBuilder addItemStack(ItemStack stack) {
			return add(EmiStack.of(stack));
		}

		@Override
		public RecipeSlotBuilder addItemStacks(List<ItemStack> stacks) {
			stacks.forEach(stack -> add(EmiStack.of(stack)));
			return this;
		}

		@Override
		public RecipeSlotBuilder addFluidStack(FluidStack stack) {
			return add(NeoForgeEmiStack.of(stack));
		}

		@Override
		public RecipeSlotBuilder addFluidIngredient(SizedFluidIngredient ingredient) {
			return add(NeoForgeEmiIngredient.of(ingredient));
		}

		@Override
		public RecipeSlotBuilder addRichTooltipCallback(SlotTooltipCallback callback) {
			tooltipCallbacks.add(callback);
			return this;
		}

		@Override
		public RecipeSlotBuilder setCustomRenderer(SlotRenderer renderer) {
			this.renderer = renderer;
			return this;
		}
	}

	/** A slot at the category's 16x16 stack position, with its rich tooltip callbacks and optional custom renderer. */
	private static final class CreateSlotWidget extends SlotWidget {
		private final SlotSpec slot;

		CreateSlotWidget(SlotSpec slot) {
			super(slot.ingredient(), slot.x - 1, slot.y - 1);
			this.slot = slot;
		}

		@Override
		public Bounds getBounds() {
			if (slot.renderer != null)
				return new Bounds(x, y, slot.renderer.getWidth() + 2, slot.renderer.getHeight() + 2);
			return super.getBounds();
		}

		@Override
		public void drawStack(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
			if (slot.renderer == null) {
				super.drawStack(graphics, mouseX, mouseY, delta);
				return;
			}
			ItemStack displayed = displayedStack().getItemStack();
			if (displayed.isEmpty())
				return;
			graphics.pose()
				.pushMatrix();
			graphics.pose()
				.translate(x + 1, y + 1);
			slot.renderer.render(graphics, displayed);
			graphics.pose()
				.popMatrix();
		}

		/** The stack shown right now; EMI cycles multi-stack slots once a second. */
		private EmiStack displayedStack() {
			List<EmiStack> stacks = getStack().getEmiStacks();
			if (stacks.isEmpty())
				return EmiStack.EMPTY;
			return stacks.get((int) (System.currentTimeMillis() / 1000 % stacks.size()));
		}

		@Override
		public List<ClientTooltipComponent> getTooltip(int mouseX, int mouseY) {
			List<ClientTooltipComponent> tooltip = super.getTooltip(mouseX, mouseY);
			if (slot.tooltipCallbacks.isEmpty() || tooltip.isEmpty())
				return tooltip;
			List<ClientTooltipComponent> lines = new ArrayList<>(tooltip);
			EmiStack displayed = displayedStack();
			SlotView view = new SlotView() {
				@Override
				public Optional<ItemStack> getDisplayedItem() {
					ItemStack stack = displayed.getItemStack();
					return stack.isEmpty() ? Optional.empty() : Optional.of(stack);
				}

				@Override
				public Optional<FluidStack> getDisplayedFluid() {
					if (!(displayed.getKey() instanceof net.minecraft.world.level.material.Fluid fluid))
						return Optional.empty();
					return Optional.of(new FluidStack(fluid, (int) displayed.getAmount(),
						displayed.getComponentChanges()));
				}
			};
			SlotTooltip builder = new SlotTooltip() {
				private int afterName = Math.min(1, lines.size());

				@Override
				public void add(Component line) {
					lines.add(EmiTooltipComponents.of(line));
				}

				@Override
				public void insertAfterName(List<Component> added) {
					for (Component line : added)
						lines.add(afterName++, EmiTooltipComponents.of(line));
				}
			};
			slot.tooltipCallbacks.forEach(callback -> callback.onTooltip(view, builder));
			return lines;
		}
	}
}
