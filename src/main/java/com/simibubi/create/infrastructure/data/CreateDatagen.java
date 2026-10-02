package com.simibubi.create.infrastructure.data;

import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.simibubi.create.AllKeys;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.api.data.recipe.BaseRecipeProvider;
import com.simibubi.create.compat.curios.CuriosDataGenerator;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.data.CreateDatamapProvider;
import com.simibubi.create.foundation.data.DamageTypeTagGen;
import com.simibubi.create.foundation.data.recipe.CreateMechanicalCraftingRecipeGen;
import com.simibubi.create.foundation.data.recipe.CreateRecipeProvider;
import com.simibubi.create.foundation.data.recipe.CreateSequencedAssemblyRecipeGen;
import com.simibubi.create.foundation.data.recipe.CreateStandardRecipeGen;
import com.simibubi.create.foundation.ponder.CreatePonderPlugin;
import com.simibubi.create.foundation.utility.FilesHelper;
import com.tterrag.registrate.providers.ProviderType;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.neoforged.neoforge.common.CommonHooks;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.createmod.ponder.api.client.PonderIndex;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;

import net.neoforged.neoforge.data.event.GatherDataEvent;

public class CreateDatagen {
	// PORT(26.1): GatherDataEvent is fired per mod and split into Client/Server runs, and ExistingFileHelper is
	// gone. Like Registrate (which generates everything from the client run), Create generates both its client
	// and server data from GatherDataEvent.Client.

	public static void gatherDataHighPriority(GatherDataEvent.Client event) {
		if (!Create.ID.equals(event.getModContainer().getModId()))
			return;
		bindDefaultItemComponents(event.getLookupProvider());
		addExtraRegistrateData();
	}

	/**
	 * PORT(26.1): default item components are bound only when server resources (re)load, which a data run never
	 * does, so any {@code ItemStack} built during datagen throws "Components not bound yet". Vanilla's generators avoid
	 * stacks; Create's (Ponder tag icons, advancement icons, recipe results via Registrate) still build them, as they
	 * did in 1.21. Binds them once, the same way ReloadableServerResources does, from the datagen registry lookup.
	 */
	private static void bindDefaultItemComponents(CompletableFuture<HolderLookup.Provider> lookupProvider) {
		// Datagen lookups hand out unbound tags as HolderSet.emptyNamed - an anonymous HolderSet.Named subclass.
		// NeoForge's dev-only component check already accepts HolderSet.Named (identity semantics); this subclass is
		// the same thing, so it is accepted too (vanilla banner patterns hold one directly).
		CommonHooks.markComponentClassAsValid(HolderSet.emptyNamed(new HolderOwner<BannerPattern>() {},
			TagKey.create(Registries.BANNER_PATTERN, Create.asResource("datagen"))).getClass());
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookupProvider.join())
			.forEach(DataComponentInitializers.PendingComponents::apply);
	}

	public static void gatherData(GatherDataEvent.Client event) {
		if (!Create.ID.equals(event.getModContainer().getModId()))
			return;

		DataGenerator generator = event.getGenerator();
		PackOutput output = generator.getPackOutput();
		CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();

		generator.addProvider(true, AllSoundEvents.provider(generator));

		GeneratedEntriesProvider generatedEntriesProvider = new GeneratedEntriesProvider(output, lookupProvider);
		lookupProvider = generatedEntriesProvider.getRegistryProvider();
		generator.addProvider(true, generatedEntriesProvider);

		generator.addProvider(true, new CreateRecipeSerializerTagsProvider(output, lookupProvider));
		generator.addProvider(true, new CreateContraptionTypeTagsProvider(output, lookupProvider));
		generator.addProvider(true, new CreateMountedItemStorageTypeTagsProvider(output, lookupProvider));
		generator.addProvider(true, new DamageTypeTagGen(output, lookupProvider));
		generator.addProvider(true, new AllAdvancements(output, lookupProvider));
		generator.addProvider(true, new BaseRecipeProvider.Runner(output, lookupProvider,
				CreateStandardRecipeGen::new, "Create's Standard Recipes"));
		generator.addProvider(true, new BaseRecipeProvider.Runner(output, lookupProvider,
				CreateMechanicalCraftingRecipeGen::new, "Create's Mechanical Crafting Recipes"));
		generator.addProvider(true, new BaseRecipeProvider.Runner(output, lookupProvider,
				CreateSequencedAssemblyRecipeGen::new, "Create's Sequenced Assembly Recipes"));
		generator.addProvider(true, new CreateDatamapProvider(output, lookupProvider));
		generator.addProvider(true, new VanillaHatOffsetGenerator(output, lookupProvider));
		generator.addProvider(true, new CuriosDataGenerator(output, lookupProvider));
		generator.addProvider(true, new CreateEnchantmentTagsProvider(output, lookupProvider));
		generator.addProvider(true, new CreateWikiBlockInfoProvider(output));

		CreateRecipeProvider.registerAllProcessing(generator, output, lookupProvider);
	}

	private static void addExtraRegistrateData() {
		CreateRegistrateTags.addGenerators();

		Create.registrate().addDataGenerator(ProviderType.LANG, provider -> {
			BiConsumer<String, String> langConsumer = provider::add;
			provideDefaultLang("interface", langConsumer);
			provideDefaultLang("tooltips", langConsumer);
			AllAdvancements.provideLang(langConsumer);
			AllSoundEvents.provideLang(langConsumer);
			AllKeys.provideLang(langConsumer);
			providePonderLang(langConsumer);
			new TagLangGenerator(langConsumer).generate();
		});
	}

	private static void provideDefaultLang(String fileName, BiConsumer<String, String> consumer) {
		String path = "assets/create/lang/default/" + fileName + ".json";
		JsonElement jsonElement = FilesHelper.loadJsonResource(path);
		if (jsonElement == null)
			throw new IllegalStateException(String.format("Could not find default lang file: %s", path));
		JsonObject jsonObject = jsonElement.getAsJsonObject();
		for (Entry<String, JsonElement> entry : jsonObject.entrySet())
			consumer.accept(entry.getKey(), entry.getValue().getAsString());
	}

	private static void providePonderLang(BiConsumer<String, String> consumer) {
		// Register this since FMLClientSetupEvent does not run during datagen
		PonderIndex.addPlugin(new CreatePonderPlugin());
		PonderIndex.getLangAccess().provideLang(Create.ID, consumer);
	}
}
