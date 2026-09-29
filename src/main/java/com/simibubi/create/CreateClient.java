package com.simibubi.create;

import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.compat.Mods;
import com.simibubi.create.compat.ftb.FTBIntegration;
import com.simibubi.create.compat.pojav.PojavChecker;
import com.simibubi.create.compat.sodium.SodiumCompat;
import com.simibubi.create.content.contraptions.glue.SuperGlueSelectionHandler;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.simibubi.create.content.decoration.encasing.CasingConnectivity;
import com.simibubi.create.content.equipment.bell.SoulPulseEffectHandler;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonRenderHandler;
import com.simibubi.create.content.equipment.zapper.ZapperRenderHandler;
import com.simibubi.create.content.fluids.potion.PotionFluid;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelRenderer;
import com.simibubi.create.content.schematics.client.ClientSchematicLoader;
import com.simibubi.create.content.schematics.client.SchematicAndQuillHandler;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import com.simibubi.create.content.trains.GlobalRailwayManager;
import com.simibubi.create.foundation.ClientResourceReloadListener;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsClient;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import com.simibubi.create.foundation.model.ModelSwapper;
import com.simibubi.create.foundation.ponder.CreatePonderPlugin;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.infrastructure.gui.CreateMainMenuScreen;

import com.simibubi.create.foundation.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.ponder.api.client.PonderIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@Mod(value = Create.ID, dist = Dist.CLIENT)
public class CreateClient {

	public static final ModelSwapper MODEL_SWAPPER = new ModelSwapper();
	public static final CasingConnectivity CASING_CONNECTIVITY = new CasingConnectivity();

	public static final ClientSchematicLoader SCHEMATIC_SENDER = new ClientSchematicLoader();
	public static final SchematicHandler SCHEMATIC_HANDLER = new SchematicHandler();
	public static final SchematicAndQuillHandler SCHEMATIC_AND_QUILL_HANDLER = new SchematicAndQuillHandler();
	public static final SuperGlueSelectionHandler GLUE_HANDLER = new SuperGlueSelectionHandler();

	public static final ZapperRenderHandler ZAPPER_RENDER_HANDLER = new ZapperRenderHandler();
	public static final PotatoCannonRenderHandler POTATO_CANNON_RENDER_HANDLER = new PotatoCannonRenderHandler();
	public static final SoulPulseEffectHandler SOUL_PULSE_EFFECT_HANDLER = new SoulPulseEffectHandler();
	public static final GlobalRailwayManager RAILWAYS = new GlobalRailwayManager();
	public static final ValueSettingsClient VALUE_SETTINGS_HANDLER = new ValueSettingsClient();

	public static final ClientResourceReloadListener RESOURCE_RELOAD_LISTENER = new ClientResourceReloadListener();

	public CreateClient(IEventBus modEventBus) {
		onCtorClient(modEventBus);
	}

	public static void onCtorClient(IEventBus modEventBus) {
		IEventBus neoEventBus = NeoForge.EVENT_BUS;

		modEventBus.addListener(CreateClient::clientInit);
		modEventBus.addListener(CreateClient::registerFluidModels);
		modEventBus.addListener(CreateClient::registerFluidExtensions);
		modEventBus.addListener(AllParticleTypes::registerFactories);

		AllInstanceTypes.init();

		MODEL_SWAPPER.registerListeners(modEventBus);

		ZAPPER_RENDER_HANDLER.registerListeners(neoEventBus);
		POTATO_CANNON_RENDER_HANDLER.registerListeners(neoEventBus);

		Mods.FTBLIBRARY.executeIfInstalled(() -> () -> FTBIntegration.init(modEventBus, neoEventBus));
		Mods.SODIUM.executeIfInstalled(() -> () -> SodiumCompat.init(neoEventBus));
		PojavChecker.init();
	}

	// FluidType.initializeClient was removed. Register fog hooks on the client mod bus so they are
	// actually invoked; source and flowing fluids share a FluidType and need only one registration.
	private static void registerFluidExtensions(RegisterClientExtensionsEvent event) {
		for (var entry : java.util.List.of(AllFluids.POTION, AllFluids.HONEY, AllFluids.CHOCOLATE)) {
			AllFluids.TintedFluidType type = (AllFluids.TintedFluidType) entry.get().getFluidType();
			event.registerFluidType(new IClientFluidTypeExtensions() {
				@Override
				public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
					float darkenWorldAmount, Vector4f fluidFogColor) {
					Vector3f color = type.getCustomFogColor();
					if (color != null)
						fluidFogColor.set(color.x(), color.y(), color.z(), 1f);
				}

				@Override
				public void modifyFogRender(Camera camera, FogEnvironment environment, float renderDistance,
					float partialTick, FogData fogData) {
					float modifier = type.getFogDistanceModifier();
					if (modifier != 1f) {
						fogData.environmentalStart = -8f;
						fogData.environmentalEnd = 96f * modifier;
					}
				}
			}, type);
		}
	}

	private static void registerFluidModels(RegisterFluidModelsEvent event) {
		event.register(new FluidModel.Unbaked(
			new Material(Create.asResource("fluid/potion_still")),
			new Material(Create.asResource("fluid/potion_flow")),
			null,
			PotionFluid.TINT_SOURCE), AllFluids.POTION.get(), AllFluids.POTION.get().getFlowing());
		event.register(new FluidModel.Unbaked(
			new Material(Create.asResource("fluid/tea_still")),
			new Material(Create.asResource("fluid/tea_flow")),
			null,
			null), AllFluids.TEA.get(), AllFluids.TEA.get().getFlowing());
		event.register(new FluidModel.Unbaked(
			new Material(Create.asResource("fluid/honey_still")),
			new Material(Create.asResource("fluid/honey_flow")),
			null,
			null), AllFluids.HONEY.get(), AllFluids.HONEY.get().getFlowing());
		event.register(new FluidModel.Unbaked(
			new Material(Create.asResource("fluid/chocolate_still")),
			new Material(Create.asResource("fluid/chocolate_flow")),
			null,
			null), AllFluids.CHOCOLATE.get(), AllFluids.CHOCOLATE.get().getFlowing());
	}

	public static void clientInit(final FMLClientSetupEvent event) {
		//BUFFER_CACHE.registerCompartment(CachedBufferer.GENERIC_BLOCK);
		//BUFFER_CACHE.registerCompartment(CachedPartialBuffers.partial);
		//BUFFER_CACHE.registerCompartment(CachedBufferer.DIRECTIONAL_PARTIAL);
		//BUFFER_CACHE.registerCompartment(KineticBlockEntityRenderer.KINETIC_BLOCK);
		//BUFFER_CACHE.registerCompartment(WaterWheelRenderer.WATER_WHEEL);
		//BUFFER_CACHE.registerCompartment(ContraptionRenderInfo.CONTRAPTION, 20);
		//BUFFER_CACHE.registerCompartment(WorldSectionElement.DOC_WORLD_SECTION, 20);

		SuperByteBufferCache.getInstance().registerCompartment(CachedBuffers.PARTIAL);
		SuperByteBufferCache.getInstance().registerCompartment(CachedBuffers.DIRECTIONAL_PARTIAL);
		SuperByteBufferCache.getInstance().registerCompartment(KineticBlockEntityRenderer.KINETIC_BLOCK);
		SuperByteBufferCache.getInstance().registerCompartment(WaterWheelRenderer.WATER_WHEEL);
		SuperByteBufferCache.getInstance().registerCompartment(ContraptionEntityRenderer.CONTRAPTION, 20);

		AllPartialModels.init();
		CustomRenderedItems.init();


		//AllPonderTags.register();
		//PonderIndex.register();
		PonderIndex.addPlugin(new CreatePonderPlugin());

		setupConfigUIBackground();
	}

	/**
	 * PORT(26.1): Catnip's config UI (ConfigScreen backgrounds, shadow state, BaseConfigScreen default action) is not
	 * part of the vendored Catnip build, so Create's themed config screen is on hold; NeoForge's configuration screen
	 * is registered instead (see ClientEvents#onLoadComplete). Restore the theming here once Catnip ships the UI.
	 */
	private static void setupConfigUIBackground() {
	}

	public static void invalidateRenderers() {
		SCHEMATIC_HANDLER.updateRenderers();
	}

	public static void checkGraphicsFanciness() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null)
			return;

		// PORT(26.1): Fabulous graphics became the "improved transparency" option.
		if (!mc.options.improvedTransparency().get())
			return;

		if (AllConfigs.client().ignoreFabulousWarning.get())
			return;

        MutableComponent text = ComponentUtils.wrapInSquareBrackets(Component.literal("WARN"))
			.withStyle(ChatFormatting.GOLD)
			.append(Component.literal(" Some of Create's visual features will not be available while Fabulous graphics are enabled!"))
			.withStyle(style -> {
                return style
                    .withClickEvent(new ClickEvent.RunCommand("/create dismissFabulousWarning"))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click here to disable this warning")));
            });

		mc.player.sendSystemMessage(text);
	}

}
