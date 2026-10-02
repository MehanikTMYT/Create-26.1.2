# Port provenance

This checkout is **not** official Create and must not be presented as such.

## Target

- Minecraft 26.1.2
- NeoForge 26.1.2.100 (as declared by the base fork; the fleet's other 26.1.2 forks run 26.1.2.21-beta — see the
  Round 33 report for why this was left as the base declared it rather than aligned in the same pass)
- Java 25, Gradle 9.1.0

## Sources and their roles

| Role | Source |
|---|---|
| Canonical semantic source | `Creators-of-Create/Create` @ `mc1.21.1/dev`, commit `0924e93639ad5f61cfc39a221d909e16f2893df1` (Create 6.0.11, MC 1.21.1) — the newest Create the authors have published |
| Official 26.x development source | **does not exist.** The official repository has no 26.x branch, no 26.x tag, and no open PR based on a 26.x branch. Newest release: `mc1.21.1-6.0.10` (2026-04-21) |
| Build base | `bladenowain-arch/Create-26.1.2` @ `port/26.1.2`, commit `a5a3ad8ee9e4b9fd34999b015ea81e8b1e34c13d` — a community fork whose tree is structurally identical to official Create and whose build already targets 26.1.2 |
| Additional 26.x porting reference | `ZurrTum/Create-Fly` @ `26.1` (Fabric/Quilt, Create 6.0.9 on MC 26.1.2) — the only *working* Create on this Minecraft version, on the wrong loader; useful for Minecraft API deltas, not for NeoForge code |
| Additional 26.2 reference | `HorizonRepublicLabs/Create` @ `26.2` — one version ahead; its build.gradle documents the same dependency situation |
| "Create: Adapted" | **does not exist.** No GitHub repository and no Modrinth project of that name was found. The scaffold that carried the name is corrected in the Round 33 addendum |

## Dependencies

None of Create's hard dependencies are published for 26.1.2 by anyone. All four were built from their own 26.1.x
sources in Round 33 and installed to the local Maven repository:

| Dependency | Source | Published coordinate |
|---|---|---|
| Registrate | `tterrag1098/Registrate` @ `26.1/dev` (`dcc30fa67b71`) | `com.tterrag.registrate:Registrate:MC26.1-1.5.0+nknown` |
| Flywheel | `IThundxr/Flywheel` @ `26.1.2/dev` (`211c2f078467`) | `dev.engine-room.flywheel:flywheel-neoforge:1.0.6-mc26.1` |
| Ponder | `Creators-of-Create/Ponder` @ `mc26.1/dev` (`bc999d42be7f`) | `net.createmod.ponder:neoforge:1.0.99999+mc26.1.2` |
| Catnip | in-tree subproject of the same Ponder repository | `net.createmod.catnip:neoforge:1.0.99999+mc26.1.2` |

`engine-room/flywheel`'s own branch named `26.1.2/dev` is **not** 26.1.2 — its `gradle.properties` declares
`minecraft_version = 1.21.1`. The same is true of the `26.1.2/dev` branches in two other Flywheel forks. Only
`IThundxr/Flywheel` carries a real 26.1.2 target (`libs.versions.toml`: `minecraft = "26.1.2"`,
`neoforge = "26.1.2.78"`). Branch names were not trusted; every one was verified by reading its build files.

### Recipe viewer: EMI (replaces JEI)

Create's recipe-viewer integration targets **EMI**, the viewer the rest of the 26.1.2 mod set uses (EMI Compendium
follows the same `@EmiEntrypoint` plugin pattern). There is no public EMI build for 26.1.2; it is built from the
fleet's own port and vendored like the hard dependencies (exact version, `exclusiveContent`):

| Dependency | Source | Vendored coordinate |
|---|---|---|
| EMI | `MehanikTMYT/emi` @ `work/26.1.2-native-emi` (`4524a4bfb4e8`, "port: update EMI for NeoForge 26.1.2") | `dev.emi:emi-neoforge:1.1.24-4524a4bf+26.1.2` (+ `api` classifier) |

SHA-256 of the vendored files (`deps/maven/dev/emi/emi-neoforge/1.1.24-4524a4bf+26.1.2/`):

- `emi-neoforge-1.1.24-4524a4bf+26.1.2.jar` — `e9d8ca6f4e80b97d1a070c11313b2118e030656cd245f6070e8d85e6afd009de`
- `emi-neoforge-1.1.24-4524a4bf+26.1.2-api.jar` — `567eb081bae1ff05d2973312ef2af4cd8e3efb234fa0dd040df98ca7a1054e60`
- `emi-neoforge-1.1.24-4524a4bf+26.1.2.pom` — `25c42fdcad3e4185a2f9f82bc334f0eb01a929465d23f56b7e177db7216bd1e5`

Create compiles against the `api` jar only (`compileOnly`) and runs the full mod in dev (`localRuntimeOnly`); EMI is an
optional runtime dependency, not declared in `neoforge.mods.toml`.

## Licence

Create's `LICENSE.md` splits the work:

- **Code: MIT** — this port may exist and be redistributed, with the copyright notice and licence text carried along.
- **Assets (`src/main/resources/assets/`): All Rights Reserved**, Copyright The Create Team / The Creators of Create.

No upstream copyright notice or licence file was modified. The asset directory is untouched, and no asset may be
redistributed from this checkout on the strength of the code licence.

## Port philosophy

Semantic backport, not a blind merge. No `git merge`, no bulk `cherry-pick`, no patch was applied blind. The one
large mechanical change in this round — the Catnip package rewrite — was driven by a class→FQN map read out of the
published dependency jar, so every rewritten import points at a type that provably exists.

## Known divergences from the base fork

- `gradle.properties`: dependency versions changed to the coordinates that actually exist.
- `build.gradle`: `mavenLocal()` added; Flywheel, Ponder and Vanillin coordinates corrected; Catnip declared
  explicitly, because the 26.1 Ponder publication no longer re-exports it.
- 898 Java files: Catnip imports rewritten (Delta 1 in `CREATE_26_1_2_API_DELTA_2026-09-05.md`).
- Recipe viewer: JEI integration (`compat/jei`) replaced by EMI (`compat/emi`). The categories moved, unchanged in
  layout, to the viewer-neutral `compat/recipeViewerCommon` (own small layout API in place of JEI's).
- Xaero's World Map integration removed; JourneyMap is the supported map mod for the train map.

## Status

Configures and resolves its dependencies. **Does not compile yet.** See the Round 33 report for what remains.
