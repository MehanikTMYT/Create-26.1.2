package com.simibubi.create.foundation.data;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.tterrag.registrate.AbstractRegistrate;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.ItemModelBuilder;
import com.tterrag.registrate.providers.generators.ModelFile;
import com.tterrag.registrate.providers.generators.RegistrateItemModelGenerator;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import com.tterrag.registrate.util.nullness.NonNullSupplier;

import net.minecraft.client.data.models.ItemModelOutput;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * Create's item model provider for Registrate 26.1 - the item-side twin of {@link CreateBlockstateProvider}.
 *
 * <p>PORT(26.1): {@code RegistrateItemModelProvider} became {@link RegistrateItemModelGenerator} (vanilla
 * {@code ItemModelGenerators}) and {@code ItemBuilder#model} takes a supplier of the callback. Item assets are now
 * two files: the model ({@code models/item/<name>.json}) and the client item definition ({@code items/<name>.json})
 * that points at it. The old provider only wrote models and the game implicitly used {@code item/<name>}; this
 * class keeps that contract: after each callback the item is bound to {@code item/<name>} unless the callback bound
 * it itself (through one of the generator's own methods).
 *
 * <p>Model builders are the {@link ItemModelBuilder} shims of the vendored Registrate build, de-duplicated by
 * location as the old provider did.
 */
public class CreateItemModelProvider extends RegistrateItemModelGenerator {

	private static final Map<RegistrateItemModelGenerator, CreateItemModelProvider> PROVIDERS = new WeakHashMap<>();

	private final Set<Item> defined;
	private final Map<Identifier, ItemModelBuilder> builders = new HashMap<>();

	protected CreateItemModelProvider(AbstractRegistrate<?> registrate, RegistrateItemModelGenerator generator,
		Set<Item> defined) {
		super(registrate, recording(generator.itemModelOutput, defined), generator.modelOutput);
		this.defined = defined;
	}

	/** Adapts a callback written against this provider to {@code ItemBuilder#model}. */
	public static <T extends Item> NonNullSupplier<NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator>> of(
		NonNullBiConsumer<DataGenContext<Item, T>, ? super CreateItemModelProvider> callback) {
		return () -> (ctx, generator) -> {
			CreateItemModelProvider provider = wrap(generator);
			callback.accept(ctx, provider);
			provider.bindDefault(ctx);
		};
	}

	public static synchronized CreateItemModelProvider wrap(RegistrateItemModelGenerator generator) {
		if (generator instanceof CreateItemModelProvider provider)
			return provider;
		return PROVIDERS.computeIfAbsent(generator, g -> {
			AbstractRegistrate<?> registrate =
				ObfuscationReflectionHelper.getPrivateValue(RegistrateItemModelGenerator.class, g, "parent");
			return new CreateItemModelProvider(registrate, g, new java.util.HashSet<>());
		});
	}

	private static ItemModelOutput recording(ItemModelOutput delegate, Set<Item> defined) {
		return new ItemModelOutput() {
			@Override
			public void accept(Item item, ItemModel.Unbaked generator, ClientItem.Properties properties) {
				defined.add(item);
				delegate.accept(item, generator, properties);
			}

			@Override
			public void copy(Item donor, Item acceptor) {
				defined.add(acceptor);
				delegate.copy(donor, acceptor);
			}

			@Override
			public void register(Item item, ClientItem clientItem) {
				defined.add(item);
				delegate.register(item, clientItem);
			}

			@Override
			public void register(Identifier identifier, ClientItem clientItem) {
				delegate.register(identifier, clientItem);
			}
		};
	}

	private <T extends Item> void bindDefault(DataGenContext<Item, T> ctx) {
		Item item = ctx.getEntry();
		if (!defined.contains(item))
			createWithExistingModel(item, modLoc("item/" + ctx.getName()));
	}

	// ---- old provider vocabulary ------------------------------------------------------------------------

	public ItemModelBuilder getBuilder(String name) {
		Identifier location = resolve(name);
		return builders.computeIfAbsent(location, loc -> new ItemModelBuilder(loc, modelOutput));
	}

	public ItemModelBuilder withExistingParent(String name, Identifier parent) {
		return getBuilder(name).parent(parent);
	}

	public ItemModelBuilder withExistingParent(String name, String parent) {
		return getBuilder(name).parent(parent);
	}

	public ModelFile.ExistingModelFile getExistingFile(Identifier location) {
		return new ModelFile.ExistingModelFile(location);
	}

	public ItemModelBuilder singleTexture(String name, Identifier parent, String textureKey, Identifier texture) {
		return withExistingParent(name, parent).texture(textureKey, texture);
	}

	public ItemModelBuilder cubeAll(String name, Identifier texture) {
		return singleTexture(name, mcLoc("block/cube_all"), "all", texture);
	}

	public ItemModelBuilder cubeColumn(String name, Identifier side, Identifier end) {
		return withExistingParent(name, mcLoc("block/cube_column")).texture("side", side)
			.texture("end", end);
	}

	public ItemModelBuilder wallInventory(String name, Identifier wall) {
		return singleTexture(name, mcLoc("block/wall_inventory"), "wall", wall);
	}

	public ItemModelBuilder generated(NonNullSupplier<? extends ItemLike> item) {
		return generated(item, modLoc("item/" + name(item)));
	}

	public ItemModelBuilder generated(NonNullSupplier<? extends ItemLike> item, Identifier... layers) {
		ItemModelBuilder builder = withExistingParent(name(item), "item/generated");
		for (int i = 0; i < layers.length; i++)
			builder.texture("layer" + i, layers[i]);
		return builder;
	}

	/**
	 * A flat item that switches to {@code headModel} while worn: a {@code minecraft:display_context} select.
	 *
	 * <p>PORT(26.1): replaces the {@code BakedModelWrapper} that swapped in the head model from
	 * {@code applyTransform(HEAD)}. The head model's own {@code display.head} transform still applies.
	 */
	public ItemModelBuilder generatedWithHeadModel(NonNullSupplier<? extends Item> item, Identifier headModel) {
		ItemModelBuilder flat = generated(item);
		itemModelOutput.accept(item.get(), net.minecraft.client.data.models.model.ItemModelUtils.select(
			new net.minecraft.client.renderer.item.properties.select.DisplayContext(),
			net.minecraft.client.data.models.model.ItemModelUtils.plainModel(modLoc("item/" + name(item))),
			net.minecraft.client.data.models.model.ItemModelUtils.when(net.minecraft.world.item.ItemDisplayContext.HEAD,
				net.minecraft.client.data.models.model.ItemModelUtils.plainModel(headModel))));
		return flat;
	}

	/**
	 * Binds an existing model with per-layer tint sources.
	 *
	 * <p>PORT(26.1): replaces Registrate's {@code ItemBuilder#color} - item colours live in the client item
	 * definition now, so they are emitted by datagen rather than registered at runtime.
	 */
	public void tinted(Item item, Identifier model, net.minecraft.client.color.item.ItemTintSource... tints) {
		itemModelOutput.accept(item, net.minecraft.client.data.models.model.ItemModelUtils.tintedModel(model, tints));
	}

	public ItemModelBuilder handheld(NonNullSupplier<? extends ItemLike> item) {
		return handheld(item, modLoc("item/" + name(item)));
	}

	public ItemModelBuilder handheld(NonNullSupplier<? extends ItemLike> item, Identifier texture) {
		return withExistingParent(name(item), "item/handheld").texture("layer0", texture);
	}

	public ItemModelBuilder blockItem(NonNullSupplier<? extends ItemLike> item) {
		return withExistingParent(name(item), modLoc("block/" + name(item)));
	}

	public ItemModelBuilder blockSprite(NonNullSupplier<? extends ItemLike> item) {
		return blockSprite(item, modLoc("block/" + name(item)));
	}

	public ItemModelBuilder blockSprite(NonNullSupplier<? extends ItemLike> item, Identifier texture) {
		return generated(item, texture);
	}

	private Identifier resolve(String name) {
		if (name.contains(":"))
			return Identifier.parse(name);
		return modLoc(name.startsWith("item/") || name.startsWith("block/") ? name : "item/" + name);
	}
}
