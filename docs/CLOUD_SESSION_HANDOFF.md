# Cloud session handoff

Most recent session first. Each entry: commands, compile result, counts, commits, blockers, next batch.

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
