# Cloud session handoff

Most recent session first. Each entry: commands, compile result, counts, commits, blockers, next batch.

---

## 2026-10-02 — local VPS round: compile green → first runClient, datagen, EMI (branch `cloud/create-26.1.2-prep`)

### Start / end
- Start HEAD `ea77adbc1` (docs of the 2026-10-01 session). End HEAD: the docs commit after `abeafc9bd`.
- All commits pushed to `cloud/create-26.1.2-prep` (`ff4568d55..abeafc9bd` in the last push); working tree clean
  apart from `run/` (local, uncommitted: `run/config/flywheel-client.toml` sets `backend = "flywheel:instancing"`).

### Commands
```bash
scripts/port-compile.sh ; python3 scripts/error-census.py build/port-compile.log
./gradlew serializationTest          # JAVA_HOME / GRADLE_USER_HOME as in CLAUDE.md
python3 scripts/mixin-audit.py --code
./gradlew runData                    # 26.1 data run type: clientData()
./gradlew runClient                  # Xvfb :99, llvmpipe (GL 4.5)
```

### Result
| | raw | unique | files | signatures | sites |
|---|---|---|---|---|---|
| start (`ea77adbc1`) | 434 | 217 | 46 | 90 | 142 |
| end (`abeafc9bd`) | 0 | 0 | 0 | 0 | 0 |

- `compileJava` **green** since `10e0b4e48`; every later commit kept it at 0.
- `serializationTest` **143/143** (142 + `MixinTargetLedgerTest`). `runtimeClasspath` resolves fully (`2428dc7a9`
  dropped the unresolvable 1.21-era architectury runtime dependency).
- **Mixin audit:** `scripts/mixin-audit.py --code` checks targets, INVOKE/FIELD occurrence counts, Invoker/Accessor/
  Shadow descriptors and `@Inject` handler arguments: **0 unresolved**; `MixinTargetLedgerTest` ledger empty. Four
  injections that only failed at runtime were retargeted (`5c211b30c`: lava swimming → `travelInLava`, contraption
  entity interaction → `applyMovementEmissionAndPlaySound`, `HumanoidModelMixin` → `setupAnim(HumanoidRenderState)`,
  `FlowingFluidAccessor` → `ServerLevel`).
- **Datagen:** first green `runData` (`6a5803846`), output regenerated and committed separately (`3548a7cb2`,
  `c8dc6be5a`). The diff against the 1.21 output was audited file family by file family; every recipe / blockstate /
  model / loot difference is explained (26.1 formats, Registrate 26.1 quirks fixed in Create: recipe ids no longer
  flattened, model folders kept, pipe elements as JSON, diode textures via `modLoc`, piston loot restored, fluid blocks
  get a particle-only model). Window-pane multipart part order is **nondeterministic** between runs (equivalent sets);
  those files were restored to the committed order — expect that churn after every data run.
- **runClient:** boots to the title screen (Create menu: panorama swap, GuiScene cogs), creates and joins the Create
  test world, HUD / JourneyMap minimap / creative inventory work, Create blocks render through Flywheel (instancing
  backend; see note below), Ponder index reloads once item components are bound, **EMI** shows Create's categories
  with their 3D animations. No crash in any run of this round.

### Commits (oldest first)
`d4fad9928` mixin retargets · `75ae07956` ledger test + audit tool · `2428dc7a9` runtimeClasspath resolves ·
`b8d991530`/`116587067` edit-box shadow, station map markers, ledger · `30392b257` accessor audit ($ names) ·
`2b6563c60` stealth blur / air HUD · `493648b19` clipboard item model property · `5f7318664` Sodium 0.9 API ·
`31286275b` **GuiScene facade** · `b8d717a03` JEI animations on GuiScene · `5c03bcca9` tooltips / goggle overlay ·
`35e1be7bb` main menu · `246db4cd7` screen previews · `8962d7041` schematic preview, ponder scenes, blueprint overlay ·
`0d11af7d1` nested map APIs · `10e0b4e48` train map → **compileJava green** · `c411e8050` Xaero mixin ·
`5c211b30c` runtime-only mixin failures + audit v2 · `09afc2ed4` mod construction / registration ·
`6a5803846` first green runData · `3548a7cb2` generated output · `b0b77782a` GuiScene blocks as 1.21 GUI blocks ·
`0fb427411` first title screen (Ponder, fluid models, atlases, UVs) · `3de70159c` world creation ·
`c8dc6be5a` datagen follow-up · `ff4568d55` Flywheel AT workaround · `3473d675e` **Xaero's World Map removed** ·
`e825e3916` GuiScene layering by posed bounds · `9dff7ffca` **text colours (1.21 `adjustColor`)** ·
`abeafc9bd` **JEI → EMI**.

### Behaviour-sensitive decisions (review these)
1. **Item/fluid components are bound only when datapack data loads.** Nothing may build an `ItemStack`/`FluidStack`
   before that (mod construction, registration, datagen, datapack decoding, title screen). Templates
   (`ItemStackTemplate`/`FluidStackTemplate`, lazy `create()`) and deferral are used: advancement icons and criteria,
   potato projectile drops, processing fluid results, sequenced assembly transitional item, Ponder index
   (`DefaultDataComponentsBoundEvent`), title-screen button (blits `goggles.png`).
2. **`create:fluid_components`** (`ComponentsFluidIngredient`): NeoForge 26.1.2.100's `DataComponentFluidIngredient`
   builds FluidStacks in its constructor and cannot be decoded with recipes; potion fluid ingredients use Create's own
   type. Datagen output changed accordingly.
3. **Gametest environment** is `create:default` (vanilla's `minecraft:default` is now a registry entry).
4. **Flywheel:** the vendored jar's `mods.toml` points at a wrong AT path, so its AT is never applied; Create's AT
   adds `public com.mojang.blaze3d.opengl.GlDevice`. Under llvmpipe (GL 4.5) the indirect backend needs GLSL 4.60 —
   environment-only; local runs use the instancing backend (`run/`, not committed).
5. **Atlases / UVs:** 26.1 checks the blocks atlas first and an item model must use one atlas. `blocks.json` /
   `items.json` / `armor_trims.json` were adjusted and a few item/block model UVs shifted into 0..16 (creative motor,
   goggles, extendo grip) — **visual check of those models still pending**.
6. **GuiScene** draws blocks like 1.21 `ModelBlockRenderer#renderModel` (white/element colour, full bright, no
   overlay, quad's item render type); its PiP bounds now include the GUI pose (layering).
7. **Text colours:** `LegacyTextColor.adjust` = 1.21 `Font.adjustColor` on every Create text call; colours with an
   explicit alpha are unchanged.
8. **Xaero's World Map** integration removed at the user's request; the train map supports JourneyMap and FTB Chunks.
9. **JEI → EMI** at the user's request (the mod set uses EMI). Categories keep their layout; recipes repeated by
   automation categories or generated (spout/drain, toolbox colouring) carry EMI synthetic ids; hidden items follow
   Create's creative-tab exclusions (EMI lists every registered item). Stock keeper search sync uses EMI's search.
   Not exercised at runtime: ghost-slot drag and drop, blueprint / stock keeper transfer.
10. Kept from earlier analysis: mechanical crafting keeps `show_notification`; the chain recipe id stays `chain`;
    piston loot restored; `RenderTooltipEvent.Color` is no longer posted; `en_ud` glyphs; Neapolitan milk handling
    matches upstream `1d0af12`.

### Remaining
- Runtime verification gaps: ghost drag-and-drop (filters, schedule, linked controller), blueprint and stock keeper
  recipe transfer in EMI; UV-shifted models; Create's own screens one by one now that their text is visible.
- EMI dev-mode warnings: untranslated tags `c:buckets/chocolate`, `c:drinks/tea`, `c:foods/chocolate`,
  `create:repairs_cardboard_armor` (need `tag.item.*` lang entries via datagen).
- Indirect Flywheel backend on real GL 4.6 hardware (only instancing was tested).
- Optional compat (phase 7) not started: Curios / ComputerCraft / FTB in a running client.

### Recommended next batch
1. Walk Create's screens and HUDs in runClient (schematic table/cannon, station, schedule, stock keeper, filters,
   clipboard, value settings) — the text-colour fix makes many of them readable for the first time.
2. EMI interactions: drag-drop onto filters, blueprint fill, stock keeper ordering.
3. Lang entries for the untranslated tags; re-run datagen.
4. Visual check of the UV-shifted models; then gameplay smoke tests (kinetics, contraptions, trains).

---

## 2026-10-01 — local VPS session after Cloud + Codex (branch `cloud/create-26.1.2-prep`)

### Checkpoint found
- HEAD `b3014535b` (Codex), in sync with `cloud/cloud/create-26.1.2-prep`; four files staged = Codex's interrupted
  entity WIP, byte-identical to `backup/codex-entity-wip-2026-09-29` (`a35b2396f`). It compiled with no errors in those
  files and was committed as `d1585ccd0`.
- Start: **raw 1024 / unique 512 / 166 files**, normalized 251 signatures / 363 sites. serializationTest **142/142**
  (the 21-vs-19 ledger failures reported for the Cloud recovery were already fixed by Codex).
  The docs below this entry stopped at `cd7f659`; Cloud/Codex commits after that were not recorded here.

### Commands
```bash
scripts/port-compile.sh ; python3 scripts/error-census.py build/port-compile.log
./gradlew serializationTest --no-daemon --rerun-tasks   # JAVA_HOME/GRADLE_USER_HOME as in CLAUDE.md
```

### Result
| | raw | unique | files | signatures | sites |
|---|---|---|---|---|---|
| start (`b3014535b` + staged WIP) | 1024 | 512 | 166 | 251 | 363 |
| end (`d919ec7d5`) | 434 | 217 | 46 | 90 | 142 |

serializationTest 142/142 after every commit. All commits pushed to `cloud`.

### Commits (oldest first)
`d1585ccd0` Codex entity/portal WIP · `804020e3d` dynamic-layer extraction hook + hat layer · `90cfc0acb` backtank layer ·
`ab1c82b51` goggles curio · `2a659c566` custom armor pieces / AddLayers · `6a260ef56` first-person hands + player events ·
`6f5f2a4bb` BakedModel retired from model hooks · `f13ec7f64` fake-player inventories, fuel values · `1ac4cb999` block
outlines · `bd5db4475` symmetry mirror · `b205153a4` clocks · `9ffe2d6e1` filter attributes · `9553b802b` legacy items ·
`811fa9a9b` commands · `09446db72` pipe effects/potion fluid · `5a3c19dd8` gametests · `a95976f61` datagen ·
`3f293452b` extendo grip interaction · `95d4711b5` gameplay renames · `391af5ec2` **fix**: fan smoking/splashing
restored from upstream · `5d3b51d52` special recipe serializers, arm campfire · `cb1628da5` spawners/schematics/
advancements · `6c2ee8572` keys, arm pose mixin · `3ca620cf2` fluid ingredient codec · `b4af9b631` BlockHelper /
DynamicComponent / DynamicPack · `df62d208d` storage close hook, toolbox pick · `6fd1ff3f0` Flywheel visuals ·
`d919ec7d5` debug info.

### Behaviour-sensitive decisions (review these)
1. **RenderLayer extraction hook.** 26.1 layers get only the render state. `LivingEntityRendererMixin` calls
   `ExtractingRenderLayer#extractForLayer` at the tail of `LivingEntityRenderer#extractRenderState`; layers stash
   per-state data in a `WeakHashMap` keyed by the (per-frame) state and consume it in `submit`.
2. **Hats:** AgeableListModel/HierarchicalModel are gone; baby head offset/scale special case dropped (baby
   variants are separate models now).
3. **Layered (netherite) backtank:** inner layer drawn on a Create-baked inner-deformation body+arms model
   (`create:layered_armor#inner_chest`); baby wearers fall back to vanilla.
4. **Package boxes / cardboard disguise:** shared cached buffer under deferred submission fixed (`deferredPartial`).
5. **Deployer fake-player inventory** keeps the 1.21.1 list format (armour 100+, off hand 150) via
   `PlayerInventoryNbt`; plain 26.1 `Inventory#load` would drop those entries from existing saves.
6. **Clocks:** `DimensionType#natural()` gone; Create clocks tell time only in the overworld, matching vanilla
   26.1's `items/clock.json`. Modded `natural: true` dimensions now count as unnatural.
7. **Milk spill** removes all effects (NeoForge effect cures are gone; vanilla milk = clear_all_effects).
8. **Extendo grip:** interactAt+interact merged in 26.1; only the specific event is sent, server calls
   `interactOn(entity, hand, location)` once.
9. **Fan processing:** commit `422a405ca` (bladenowain-arch, pre-Cloud) had rewritten SmokingType/SplashingType with
   invented behaviour and nonexistent APIs; restored from upstream. Treat other commits from that author with
   suspicion when a file looks unlike upstream.
10. **Fluid ingredients:** Create writes the 26.1 `SizedFluidIngredient` form and still reads the NeoForge 1.21
    flat form and its own older form.
11. **Keybinds:** own `create:create` category; vendored Catnip `ConflictSafeKeyMapping` overrides nothing (javap),
    so conflict-safe keys are plain mappings.
12. Goggles head model and chromatic compound tint moved into datagen (client item definitions) — **datagen must
    be re-run**; `src/generated` predates 26.1 (no `items/*.json`, 1.21 ingredient JSON).

### Runtime-only risks found (invisible to compileJava)
- Mixin targets are strings: `HumanoidArmorLayerMixin` / accessor were pointing at removed 1.21 members (fixed);
  other mixins/accessors have not been audited against 26.1 names — do that before `runClient`.

### Remaining (217 unique)
compat 124 (train map JourneyMap/FTB/Xaero ~70, JEI animations/categories ~35, Sodium 7), GUI 3D-in-2D (still
Catnip-blocked: `mulPose(Quaternionf)` on `Matrix3x2fStack`, `bufferSource()`), main menu / `RemovedGuiUtils`,
ponder `FrogAndConveyorScenes`, `NoShadowFontWrapper` (Font API), `StationMapDecorationRenderer` (map decoration
render API), HUD overlays (`RemainingAirOverlay`, `CardboardArmorStealthOverlay`), `ClipboardOverrides`
(ItemProperties -> item model property), schematic `BlockEntityRenderHelper`.

### Recommended next batch
1. Audit every mixin/accessor target against 26.1 (runtime blocker). 2. `NoShadowFontWrapper` + map decoration
renderer (font/text submit API). 3. HUD overlays on `GuiGraphicsExtractor`. 4. Clipboard item model property
(select property + datagen). 5. Re-run datagen and diff. 6. Train map compat per mod API.

---

## 2026-09-29 — cloud prep + first migration batches (branch `cloud/create-26.1.2-prep`)

### Environment / reproducibility

- Container ships Java 21 only; `scripts/ensure-jdk25.sh` installs Temurin 25.0.4.1 into `/opt/jdk`.
  `.claude/hooks/session-start.sh` does this automatically in cloud sessions and exports `JAVA_HOME`.
- Custom deps served exclusively from `deps/maven` (`exclusiveContent`), exact versions (Ponder and Flywheel were
  open ranges). Unreferenced `*-common` artifacts removed. `mavenLocal()` opt-in via `-PuseMavenLocal`.
- Verified with no `~/.m2`, empty `GRADLE_USER_HOME`, `-Dmaven.repo.local=/tmp/create-cloud-m2`:
  compile and runtime classpaths resolve every custom module.
- Maven Central returned HTTP 429 once during a `--refresh-dependencies` run; a plain re-run reused the cache.
- Provenance finding: the vendored `Registrate MC26.1-1.5.0+nknown` jar contains legacy shims
  (`ConfiguredModel`, `ModelFile`, `BlockModelProvider`, `BlockModelBuilder`, `ItemModelBuilder`, `ModelBuilder`)
  that are **not** in upstream `tterrag1098/Registrate@dcc30fa`. Their source is not in this repository; the
  datagen adapters depend on them. If Registrate is ever rebuilt, these classes must be carried over.

### Commands

```bash
scripts/port-compile.sh                 # compileJava census (isolated Gradle home, Java 25)
python3 scripts/error-census.py build/port-compile.log
./gradlew serializationTest --no-daemon -Dmaven.repo.local=/tmp/create-cloud-m2   # with JAVA_HOME/GRADLE_USER_HOME as above
```

### Results

| | raw `error:` | unique | files |
|---|---|---|---|
| start (`cc8f22a`, = VPS baseline) | 5668 | 2834 | 693 |
| end (`cd7f659`) | 1468 | 734 | — |

`compileJava` still fails (expected). `serializationTest`: 142/142 passing.

### Commits

| Commit | Content |
|---|---|
| `b4e948c`… | build pins + exclusive vendored repo + scripts; docs/agent guide/session hook |
| `0602ebe` | capability bridge (both directions), `CreateLangBuilder.forGoggles`, block hook signatures, `ComponentJson`, commands, inventory accessors |
| `a66d752` | Registrate 26.1 datagen: `CreateBlockstateProvider`, `CreateItemModelProvider`, `CreateIngredients`, tags, datagen entrypoint |
| `ffd8fbe` | placement helpers, waterlogging ticks, interaction results, `ProcessingRecipe` contract |
| `23dc678` | tooltips, BE item data, entity save/hurt/kill boundaries |
| `5a76851` | translucent layer declarations kept on record; Round 48/49 ledger tests reconciled |
| `2238f7e` | vanilla renames (farmland, use animation, interaction range, build height, clock, break event, remainders) |
| `b2300bc` | `CreateNBTHelper`, `ValueIOSerializable` inventories, attachment serializer, debug hooks |
| `454f577` | `CreateRecipes` side-agnostic recipe access |
| `0c7f3ed` | armor: `ArmorMaterial` records, `humanoidArmor`, equipment JSON, texture client extension, trim mixin |
| `d5a498c` | `ToolMaterial` cardboard sword, Builder's Tea consumable, mob effect renames, tag checks |
| `a390bf0` | item particles (`ItemHelper.itemParticle`), `ChunkPos.containing`, cooldowns, registry `getValue`, int arrays |
| `0d2f5fa` | `RecipeData` for foreign recipe ingredients / shaped grids / results (−70) |
| `e48ef41` | 26.1 particle API: render-state quads, provider signature, `FluidModels`, cube particle group (−133) |
| `30c225c` | vanilla renames 1 (−89) |
| `b89dbf7` | BE/entity serialization boundaries (−53) |
| `08d1ac0` | vanilla renames 2 (−43) |
| `cdb9233` | `VirtualRenderWorld` on the 26.1 `Level` contract (−38) |
| `e84edd2` | HUD overlays as `GuiLayer` (−27) |
| `546b56a` | optional NBT getters, codec positions, chat events, holder sounds (−37) |
| `1991c2c` | vanilla renames 3 (−38) |
| `2b2059d` | entity renderers on render states (−24) |
| `a05bd13` | ComputerCraft compat (−24) |
| `7ef2d7a` | datagen: shape families, recipe builders, loot functions (−68) |
| `a1ef2f7` | ingredients without empty/value types (−25) |
| `c385e6b` | minecarts; rail pass hook restored via mixin (−59) |
| `6cc398d` | item/block/world-wrapper hooks (−31) |
| `6a1b412` | entity hooks, interpolation, optional UUID serializer (−47) |
| `cd7f659` | saved data types with legacy file migration, special recipes (−20) |

### Decisions worth reviewing

1. `neighborChanged` position-dependent bodies (Round 48 left them unmigrated) now use the conservative
   `NeighborUpdate` rule; recorded in `NeighborContextMigrationTest`.
2. Registrate datagen migrated through adapters extending the new generators rather than rewriting ~220 callbacks;
   `CreateBlockStateModels` remains the rotation/dispatch core.
3. A regression from an earlier round was fixed: non-natural palette stone blocks generated a model but no
   blockstate (upstream 1.21.1 calls `simpleBlock`).

### Remaining blockers / next batches (see `docs/PORT_STATE.md` for counts)

1. **GUI 3D-in-2D** (~80) is blocked on the vendored Catnip: its `GuiGameElement` ignores rotations and has no
   `PartialModel` element. Needs Catnip work (or a Create-side picture-in-picture renderer) before JEI animations
   and screens can be ported faithfully.
2. **Render layers** (~45): backtank/hat/goggles curio layers and layered armor on render states.
3. **Remaining renderers and client events** (~85): `ItemRenderer`/`BakedModel` users, schematic renderer,
   `RenderLevelStageEvent` stages, main menu panorama, `RemovedGuiUtils`.
4. **JEI** (~90) and **train map** (~70) compat.
5. Decide the `DimensionType.natural()` replacement (clocks).
6. Runtime: fix `architectury-neoforge` resolution before `runClient`; run datagen and diff against
   `src/generated` (validates the datagen adapters and the new stairs/slab/wall/pane helpers).
