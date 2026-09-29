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

## Status

Configures and resolves its dependencies. **Does not compile yet.** See the Round 33 report for what remains.
