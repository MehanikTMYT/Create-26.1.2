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

- `dev.architectury:architectury-neoforge:20.0.7+neoforge` (`localRuntimeOnly`, needed only by the FTB map compat at
  runtime) **fails to resolve** on `runtimeClasspath`. It does not affect `compileJava`. Fix before `runClient`.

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
