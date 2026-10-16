# Port state

Living document. Update the numbers table and the family list at the end of every work round.

## Build reproducibility

- Custom Create-ecosystem dependencies resolve exclusively from `deps/maven/` (see `CLAUDE.md`). Verified in a
  container with **no `~/.m2` at all**, an empty `GRADLE_USER_HOME`, and `-Dmaven.repo.local` pointing at an empty
  directory: `compileClasspath` and `runtimeClasspath` resolve every custom module.
- Ponder was declared as `strictly [1.0.99999+mc26.1.2,)` + `prefer`. Open ranges force version listing across
  every repository and could select a public build for another MC version; it is now `strictly 1.0.99999+mc26.1.2`.
  Flywheel had the same problem (`[1.0.6-mc26.1,2.0)`) and is now exact too. The *published* jarJar range users see
  is still driven by `flywheel_version_range` in the mod metadata template.
- Removed unreferenced vendored artifacts: `ponder:common`, `flywheel-common`, `vanillin-common` (the neoforge jars
  already contain those classes; no POM/module metadata references them).
- Java: the cloud image ships only Java 21. `scripts/ensure-jdk25.sh` provisions Temurin 25; Gradle then reports
  `Java: 25.0.4.1 ... (Eclipse Adoptium)`.

### Known non-compile dependency issue

- Resolved 2026-10-02 (`2428dc7a9`): the 1.21-era `architectury-neoforge` runtime dependency was dropped;
  `runtimeClasspath` resolves fully.
- EMI (`dev.emi:emi-neoforge:1.1.24-4524a4bf+26.1.2`, + `api`) is vendored in `deps/maven/` like the hard
  dependencies (exact version, `exclusiveContent`); JEI is no longer a dependency.

## Error census history

Gradle prints each diagnostic twice; "raw" = `grep -c "error:"`, "unique" = `scripts/error-census.py`.
javac's error count is **not monotone**: clearing attribution errors can expose flow-analysis errors that were
suppressed, so a batch may occasionally raise the count. Judge batches by families removed, not the raw delta alone.

| Point | Raw `error:` | Unique | Files | Notes |
|---|---|---|---|---|
| VPS baseline (custom deps) | ~5668 | — | — | before cloud prep |
| Cloud baseline `cc8f22a` + exact pins | 5668 | 2834 | 693 | identical to VPS → dependency parity confirmed |
| `0602ebe` capabilities, goggle lang, block hooks | 5216 | 2608 | 632 | |
| `a66d752` Registrate datagen adapters, tags, datagen entry | 4396 | 2198 | 591 | |
| `ffd8fbe` placement helpers, waterlogging, interaction results, recipe contract | 4162 | 2081 | 544 | |
| `23dc678` tooltips, BE item data, entity save/hurt/kill boundaries | 3968 | 1984 | 536 | |
| `2238f7e` vanilla renames (farmland, use anim, build height, clock, break event, remainders) | 3748 | 1874 | 509 | |
| `b2300bc` NBT helpers, ValueIOSerializable inventories, attachment serializer | 3530 | 1765 | 490 | |
| `454f577` CreateRecipes side-agnostic recipe access | 3464 | 1732 | 477 | serializationTest 142/142 |
| `0c7f3ed` armor: ArmorMaterial records, humanoidArmor, equipment assets | 3300 | 1650 | — | |
| `d5a498c` tool material, cardboard sword, drink consumable, mob effects | 3238 | 1619 | — | |
| `a390bf0` item particles, chunk positions, cooldowns, registry lookups | 3120 | 1560 | 445 | serializationTest 142/142 |
| `0d2f5fa` RecipeData: generic ingredients / shaped grids / results | 2980 | 1490 | 435 | |
| `e48ef41` 26.1 particle API (render-state quads, providers, fluid models, cube group) | 2714 | 1357 | 411 | |
| `30c225c` vanilla renames 1 (interaction results, ContainerInput, camera entity, game rules) | 2536 | 1268 | 384 | |
| `b89dbf7` BE/entity serialization boundaries (LerpedFloat, fluid stacks, tanks, spawn data) | 2430 | 1215 | 371 | |
| `08d1ac0` vanilla renames 2 (recipe keys, registry lookups, spawn reasons, colors, evaporation) | 2344 | 1172 | — | |
| `cdb9233` VirtualRenderWorld on the 26.1 Level contract | 2268 | 1134 | — | |
| `e84edd2` HUD overlays as NeoForge GuiLayer | 2214 | 1107 | — | |
| `546b56a` optional NBT getters, codec positions, chat events, holder sounds | 2140 | 1070 | — | |
| `1991c2c` vanilla renames 3 (hanging direction, window handle, lines, holders) | 2064 | 1032 | — | serializationTest 142/142 |
| `2b2059d` entity renderers on render states (seat, glue, potato, package, blueprint) | 2016 | 1008 | — | |
| `a05bd13` ComputerCraft 1.120 detail registries / NBT | 1968 | 984 | — | |
| `7ef2d7a` datagen: vanilla shape families, recipe builders, loot functions | 1832 | 916 | — | |
| `a1ef2f7` item/fluid ingredients without empty/value types | 1782 | 891 | — | |
| `c385e6b` minecarts on 26.1 behaviours; rail pass hook restored | 1664 | 832 | — | |
| `6cc398d` item/block/world-wrapper hooks with changed signatures | 1602 | 801 | — | |
| `6a1b412` entity hooks, interpolation, synced optional UUIDs | 1508 | 754 | — | |
| `cd7f659` saved data types, special recipes, bogey persistence | 1468 | 734 | — | serializationTest 142/142 |
| `b3014535b` Cloud + Codex (not recorded here at the time) + staged Codex WIP | 1024 | 512 | 166 | 251 sigs / 363 sites; 142/142 |
| `804020e3d`…`2a659c566` armor/hat/curio layers, layer extraction hook | 932 | 466 | 161 | |
| `6a260ef56` first-person hands, player events | 880 | 440 | 157 | |
| `6f5f2a4bb` BakedModel retired from model hooks | 824 | 412 | 154 | |
| `95d4711b5` …gameplay renames, extendo grip | 590 | 295 | 85 | |
| `6c2ee8572` keys, arm pose, mixin renames | 512 | 256 | 60 | |
| `d919ec7d5` Flywheel visuals, debug info | 434 | 217 | 46 | 90 sigs / 142 sites; 142/142 |
| `b8d717a03` GuiScene facade, JEI animations | 284 | 142 | — | 143/143 (ledger test) |
| `10e0b4e48` train map — **compileJava green** | 0 | 0 | 0 | 0 sigs / 0 sites |
| `abeafc9bd` runtime round (datagen, runClient, EMI) | 0 | 0 | 0 | 143/143; mixin audit 0 unresolved |

## Baseline error families (cloud baseline, unique diagnostics)

By area: content/equipment 402, content/kinetics 257, content/logistics 222, content/contraptions 204,
foundation/data 183, content/trains 180, content/fluids 168, compat/jei 134, AllBlocks 128, content/decoration 97,
content/redstone 80, compat/trainmap 77, content/processing 73, infrastructure/data 51, AllItems 48.

Kinds: 1519 cannot-find-symbol, 257 `@Override` without supertype method, ~130 lambda/method-reference parameter
mismatches (mostly downstream of changed functional-interface signatures).

| Family | Representative symbols / messages | ~Count |
|---|---|---|
| Registrate datagen providers | `RegistrateBlockstateProvider` (67), `RegistrateRecipeProvider` (31), `RegistrateItemModelProvider` (8), `ExistingFileHelper` (15), `addTag(TagKey)` (17), `TagKey→Named` (22), `of(TagKey<Item>)` (21) | 250+ (AllBlocks/AllItems/foundation/data) |
| Goggle tooltip API | `forGoggles(List<Component>[,int])` (50) | 50 |
| NeoForge transfer/capabilities | `Capabilities.ItemHandler` (47), `FluidHandler` (24) | 70+ |
| Rendering | `BakedModel` (21), `mulPose(Quaternionf)` (30), `bufferSource()`, `getItemRenderer()`, `PlayerRenderer`, `translucent()/cutoutMipped()`, `GlStateManager`, `Matrix3x2fStack→PoseStack` (11), `translate(double,double)` | 150+ |
| Particles | `SpriteParticleRegistration` (11), `ItemParticleOption(type, ItemStack)` (16) | 60 |
| Serialization | `serializeNBT/deserializeNBT` (18), `CompoundTag→ValueOutput/Input` (21), `Serializer` (26), `writeItemList`, `writeResourceLocation`, `Optional<CompoundTag>` | 90+ |
| Recipes | `getIngredients()` (27), `getResultItem(RegistryAccess)` (11), `getRecipeManager()` (9), `Identifier→ResourceKey<Recipe>` (7), `ProcessingRecipe.getType()` (7) | 70+ |
| Inventory/player | `Inventory.selected/items` private (29), `hasPermission(int)` (17), `canInteractWithBlock` (11), `ClickType` (8) | 70 |
| Items | `ArmorItem` (30), `UseAnim` (10), `getCraftingRemainingItem` (11), `appendHoverText` (6), `addCooldown(Item,int)` (6) | 70 |
| World/level | `LevelReader→LevelAccessor` (38), `getMinBuildHeight` (9), `getDayTime` (7), `ChunkPos` ctor (6), `FarmBlock`, `DebugPackets` (14), `BreakEvent` (10) | 100 |
| GUI | `LayeredDraw` (18), `ClickType`, `RemovedGuiUtils`, main menu/panorama | 60 |
| Compat | JEI 134, trainmap (JourneyMap/FTB/Xaero) 77, ComputerCraft 29, Curios 14 | 250 |
| Catnip/Ponder API | `PlacementHelpers.get` (19), `net.createmod.catnip.config.ui` (5), `DetailRegistry.getDetails` (14) | 40 |
| Interaction results | `InteractionResult` is abstract (16) | 16 |

## Facades added by the cloud session (extend these, do not bypass them)

| Facade | Replaces |
|---|---|
| `foundation/capability/CreateCapabilities` + `LegacyItemResourceHandler`/`LegacyFluidResourceHandler` | `Capabilities.ItemHandler/FluidHandler` (both directions: lookups and registrations), `FluidHandler.ITEM` |
| `foundation/data/CreateBlockstateProvider` / `CreateItemModelProvider` | `RegistrateBlockstateProvider` / `RegistrateItemModelProvider`; wrap callbacks with `.of(...)` |
| `foundation/data/CreateIngredients` | `Ingredient.of(TagKey)`, `DataIngredient.tag(TagKey)` |
| `foundation/data/TagGen.CreateTagsProvider` | Registrate `addTag` appenders |
| `foundation/utility/CreateLangBuilder` | Catnip `LangBuilder.forGoggles` |
| `foundation/utility/ComponentJson` | `Component.Serializer` |
| `foundation/utility/CreateNBTHelper` | Catnip `NBTHelper` item lists / AABB / identifiers / `BlockFace` NBT |
| `foundation/utility/ValueIo` (extended) | entity tag snapshots, `ValueIOSerializable` <-> tag |
| `foundation/utility/ServerEntityOps` | `Entity#kill()`, `spawnAtLocation(stack)` |
| `foundation/item/TooltipLines` | `appendHoverText(List<Component>)` |
| `foundation/item/BlockEntityItemData` | `CustomData` + `BlockEntity.addEntityType` for `BLOCK_ENTITY_DATA` |
| `foundation/item/ItemHelper` (extended) | crafting remainders, fire resistance, `Ingredient#getItems` |
| `foundation/block/NeighborUpdate` | `neighborChanged` `fromPos` (conservative rule, see `NeighborContextMigrationTest`) |
| `foundation/block/PickTarget` | `getCloneItemStack` `HitResult` |
| `foundation/block/DeclaredRenderLayers` | `addLayer(...)`; translucent declarations kept on record (see `RenderLayerOwnershipTest`) |
| `foundation/recipe/CreateRecipes` (+ `CreateClientRecipes`) | `Level#getRecipeManager()`, `recipeAccess().recipeMap()`; client recipes via NeoForge sync |
| `foundation/recipe/RecipeData` | `Recipe#getIngredients()` / `getResultItem(RegistryAccess)` on foreign recipes (`ingredients`, positional `grid`, `result`) |
| `foundation/render/FluidModels` | `IClientFluidTypeExtensions#getStillTexture/getFlowingTexture/getTintColor` (baked `FluidModel`) |
| `foundation/utility/NbtStacks` (fluid overloads) | `FluidStack#saveOptional/parseOptional` |
| `foundation/utility/ValueIo` (LerpedFloat) | Catnip `LerpedFloat#writeNBT/readNBT` |
| `content/contraptions/minecart/MinecartTrack` | `AbstractMinecart#getPos/getPosOffs`, NeoForge minecart/rail extension defaults (slope adjustment, rail/cart max speed, `moveMinecartOnRail`) |
| `content/contraptions/minecart/MinecartPassHandler` + `AbstractMinecartMixin` | NeoForge `IBaseRailBlockExtension#onMinecartPass` (removed; hook restored) |
| `foundation/utility/IgnoredInterpolation` | empty `lerpTo` overrides (ignore server position updates) |
| `foundation/utility/CreateSavedData` | `SavedData.Factory` + `DimensionDataStorage.computeIfAbsent(factory, name)`; legacy `data/<name>.dat` migration |
| `AllEntityDataSerializers.OPTIONAL_UUID` | `EntityDataSerializers.OPTIONAL_UUID` |
| `foundation/fluid/FluidHelper.stacks/sized` | `SizedFluidIngredient#getFluids`, `SizedFluidIngredient.of(TagKey, int)` |
| `api/data/recipe/BaseRecipeProvider.items()/recipeKey()` | recipe builders without an item lookup; `Identifier` recipe ids |

## Facades added 2026-10-01 (local session)

| Facade | Replaces |
|---|---|
| `foundation/render/ExtractingRenderLayer` + `mixin/client/LivingEntityRendererMixin` | per-entity reads in dynamically attached `RenderLayer`s (26.1 `submit` sees only the render state) |
| `foundation/render/LivingRendererLayers` | `EntityRenderDispatcher#getSkinMap` / protected `addLayer`; attach via `AddLayers` |
| `foundation/render/ItemDisplayTransforms` | `BakedModel#isGui3d`, `ClientHooks.handleCameraTransforms` |
| `foundation/render/BlockOutlines` | `RenderHighlightEvent.Block` (-> `ExtractBlockOutlineRenderStateEvent` + custom renderer) |
| `foundation/utility/PlayerInventoryNbt` | 1.21 `Inventory#save/load(ListTag)` incl. armour/off-hand slots |
| `foundation/utility/DimensionClocks` | `DimensionType#natural()` |
| `StandardProcessingRecipe.Serializer.of/isStandard` | getting Create's serializer/factory back from a registered `RecipeSerializer` |
| `CreateCodecs.SIZED_FLUID_INGREDIENT` (legacy-reading) | NeoForge 1.21 flat sized fluid ingredient format |

## Facades added 2026-10-02 (local round)

| Facade | Replaces |
|---|---|
| `foundation/gui/render/GuiScene` (+ `GuiSceneRenderState`/`GuiSceneRenderer`, PiP renderer) | 3D-in-GUI drawing (`mulPose` on the GUI pose, Catnip `GuiGameElement` rotations / partial models) |
| `foundation/gui/LegacyTextColor` | 1.21 `Font.adjustColor` (alpha-less colours drawn opaque) |
| `infrastructure/gui/CreatePanorama` + `GuiRendererMixin` | 1.21 per-screen `PanoramaRenderer` |
| `foundation/fluid/ComponentsFluidIngredient` (`create:fluid_components`) | NeoForge `DataComponentFluidIngredient` (builds stacks at decode time) |
| `ItemStackTemplate` / `FluidStackTemplate` in recipe params, projectile drops, advancement icons | stacks built before components are bound |
| `compat/recipeViewerCommon` (`layout/*`, `CreateRecipeCategories`, `RecipeViewerRecipes`) | JEI category API; viewer-neutral categories |
| `compat/emi` (`CreateEmiPlugin`, `CreateEmiRecipe`, handlers) | `compat/jei` |

## Remaining work (at `abeafc9bd`, 0 compile errors)

Compilation is done; what remains is runtime: screen-by-screen and gameplay verification, EMI interactions
(drag-drop, transfers), untranslated tag lang entries, UV-shifted model check, optional compat in a running client.
See the 2026-10-02 handoff entry.

## Remaining dominant families (at `d919ec7d5`, 217 unique, historical) — see CLOUD_SESSION_HANDOFF for the list

## Remaining dominant families (at `cd7f659`, 734 unique diagnostics, historical)

| Area / family | ~Count | Notes |
|---|---|---|
| GUI 3D-in-2D (JEI animations, screens, ponder scenes) | ~80 | **Blocked on Catnip**: the vendored `GuiGameElement` builder ignores `xRot/yRot/zRot` (its 2D transform and picture-in-picture state never read them) and has no `PartialModel` element. Converting Create's `mulPose` calls cannot render correctly until Catnip's 3D GUI elements are completed. |
| JEI compat (`compat/jei`) | ~90 | JEI 29 category API plus the GUI family above. |
| Train map compat (`compat/trainmap`) | ~70 | JourneyMap/FTB/Xaero API versions. |
| Armor/curio/hat render layers | ~45 | `BacktankArmorLayer`, `CreateHatArmorLayer`, `GogglesCurioRenderer`, `LayeredArmorItem`, `TrimmableArmorModelGenerator`: render-state layers. |
| Remaining renderers / `BakedModel` / `ItemRenderer` | ~40 | `GogglesModel`, `PlayerSkyhookRenderer`, `ExtendoGripRenderHandler`, schematic renderer (still immediate-mode, uses `BlockEntityRenderHelper.renderBlockEntities`). |
| Client events / main menu / GUI utils | ~45 | `RenderLevelStageEvent.Stage`, `RenderHandEvent#getMultiBufferSource`, `PanoramaRenderer`, `RemovedGuiUtils`, Catnip config UI package. |
| Block colors | ~6 | `BlockColor` → `BlockTintSource` (Registrate `.color`). |
| Remaining `@Override` mismatches | ~80 | mostly the renderer/GUI families above; plus DeployerFakePlayer, copycat hooks, AllFluids client extension. |
| Behaviour decision pending | small | `DimensionType.natural()` (clocks/cuckoo clock/time display: 26.1 clocks read `SUN_ANGLE`). |

## Known behaviour notes introduced by the cloud session

- `neighborChanged` filters that compared `fromPos` are now permissive unless an `Orientation` is supplied
  (occasional redundant checks; recorded in `NeighborContextMigrationTest`).
- `Ingredient` stacks from `ItemHelper.stacks` are plain items (no component requirements of custom ingredients).
- Client-side recipe features only see the recipe types listed in `CreateRecipes#clientRecipeTypes`.
- Custom-rotation / steam jet / basin fluid particles emit through vanilla's quad emitter; UV orientation is kept,
  quad winding now follows vanilla. Cube particles render through a Create particle group with the
  `create:cube_particle` render type (vanilla `WEATHER_NO_DEPTH_WRITE` pipeline + Catnip blank texture).
- `RecipeData.ingredients` drops the empty padding of shaped grids; positional callers use `RecipeData.grid`.
- The train HUD registers above `CONTEXTUAL_INFO_BAR` (the experience bar's new host layer).
- Cart assembler and controller rail still react to passing carts: NeoForge's removed `onMinecartPass` is called
  from `AbstractMinecartMixin` at the head of `AbstractMinecart#moveAlongTrack` (server side, both behaviours).
  Rail projections return `null` under the experimental new minecart behaviour (callers treat that as off-rail).
- Railway and logistics saved data now live at `data/create/create_tracks.dat` / `create_logistics.dat`;
  a pre-26.1 file at `data/<name>.dat` is moved there on first load.
- Bearing/gantry contraptions ignore server position packets via `IgnoredInterpolation` (was an empty `lerpTo`).
- Blueprint entities no longer snap client position updates to the block grid (`lerpTo` is gone; packets are exact).
- `releaseUsing` returns `false` for sand paper and packages (no after-use component side effects, as before).
- `architectury-neoforge:20.0.7+neoforge` (runtime-only, FTB compat) still does not resolve - fix before `runClient`.
- 2026-10-01 behaviour notes (details in the handoff): hats lose the baby head correction; layered backtank uses a
  Create-baked inner model; Create clocks tell time only in the overworld; milk spill clears all effects; extendo grip
  sends one merged interaction; deployer inventories keep the 1.21 slot layout; fan smoking/splashing restored from
  upstream after an earlier invented rewrite; goggles head model / chromatic tint / keybind category moved to data and
  need a datagen re-run.
- 2026-10-02 behaviour notes (details in the handoff): nothing builds item/fluid stacks before components are bound
  (templates / deferral); potion fluid ingredients use `create:fluid_components`; gametests use `create:default`;
  Flywheel AT workaround for `GlDevice`; atlas files and a few model UVs changed (visual check pending); GUI text keeps
  1.21 colour semantics; window-pane blockstate part order is nondeterministic across data runs; Xaero's World Map
  integration removed; JEI replaced by EMI.
- 2026-10-05 dedicated server: `runServer` now reaches "Done", accepts commands and saves (it crashed in `Create.<clinit>`
  before). Cause: 26.1 NeoForge no longer strips `@OnlyIn`, and the verifier/`invokedynamic` resolve client types used in
  common classes. Fixes: datagen factories moved to `CreateDataProviders.blockstate/itemModel(() -> callback)` (the
  providers extend client-only model generators); `CreateRegistrateClient`, `LayeredArmorRenderer`, `PotionFluidTint`,
  `*ClientHandler`/`*ClientEvents` subscriber splits; screens opened via `CreateScreens.open(() -> new X(...))`; local
  player/level through `CreateClientAccess`; particle providers built in the client classes. Checked with a
  server-classpath load sweep (all classes linked with the client distribution hidden) - remaining failures are
  client-only classes.
