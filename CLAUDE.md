# CLAUDE.md — Create → Minecraft 26.1.2 / NeoForge port

**This is an ongoing port of Create 6.0.11 (MC 1.21.1) to Minecraft 26.1.2 — not a new project.**
Tens of rounds of migration work are already in this tree. Your job is to continue it, not restart or redesign it.
Read `docs/PORT_STATE.md` (current numbers, error families, next batch) and `docs/CLOUD_SESSION_HANDOFF.md`
(last session) before touching code. `PORT_PROVENANCE.md` explains where every source and dependency came from.

## Target versions (do not change without evidence)

| | |
|---|---|
| Minecraft | 26.1.2 |
| NeoForge | 26.1.2.100 |
| Java | **25** (Gradle must run on 25; the toolchain is also 25) |
| Gradle | 9.1.0 (wrapper) |
| ModDevGradle | 2.0.144 |

## Validation commands

```bash
scripts/port-compile.sh             # compileJava in an isolated GRADLE_USER_HOME, prints the error census
scripts/port-compile.sh --refresh   # same, with --refresh-dependencies (clean-resolution proof)
python3 scripts/error-census.py build/port-compile.log   # full family/file breakdown of the last run
```

`scripts/ensure-jdk25.sh` locates (or downloads Temurin) Java 25; the cloud image only ships Java 21.
Manual equivalent:

```bash
export JAVA_HOME="$(scripts/ensure-jdk25.sh)" PATH="$JAVA_HOME/bin:$PATH"
GRADLE_USER_HOME=/tmp/create-cloud-gradle-home ./gradlew compileJava --no-daemon -Dmaven.repo.local=/tmp/create-cloud-m2
```

- **`compileJava` is expected to FAIL** until the port is complete. Thousands of Java errors are the port's
  state, not an environment failure — *provided* dependency resolution succeeded (the script exits 2 and says so
  if it did not).
- Gradle prints each javac diagnostic twice. Report both the raw `error:` line count and the unique count
  (`error-census.py` prints both); always compare like with like.
- `./gradlew serializationTest` runs the self-contained serialization/datagen-semantics tests that compile
  without `main`. Keep it green, and run it after every batch. Several of these tests are **source ledgers**
  (e.g. `NeighborContextMigrationTest`, `RenderLayerOwnershipTest`, `RemovalOwnershipTest`) that pin decisions
  earlier rounds made about *what must not be migrated blindly*. When a batch legitimately changes such a
  decision, update the ledger with the recorded rationale - never delete or loosen the check to get green.
- Maven Central sometimes answers 429 (rate limit). Re-run without `--refresh-dependencies`; the partially
  filled cache is reused.

## Custom dependency strategy

Create's hard dependencies have no public 26.1.2 builds. Custom builds (see `PORT_PROVENANCE.md`) are vendored
in `deps/maven/` and served **exclusively** from there (`exclusiveContent` in `build.gradle`):

| Module | Version |
|---|---|
| `com.tterrag.registrate:Registrate` | `MC26.1-1.5.0+nknown` |
| `net.createmod.catnip:neoforge` | `1.0.99999+mc26.1.2` |
| `net.createmod.ponder:neoforge` | `1.0.99999+mc26.1.2` |
| `dev.engine-room.flywheel:flywheel-neoforge` (+ `api` classifier) | `1.0.6-mc26.1` |
| `dev.engine-room.vanillin:vanillin-neoforge` | `1.1.3-mc26.1` |

- Versions are **exact** (`strictly x`), never open ranges: public repos carry same-coordinate builds for other
  Minecraft versions, and a range would silently select them.
- **Never** swap a custom build for a public/released one just to make resolution or compilation "work".
  Replacing Registrate `MC26.1-1.5.0+nknown` with the released `MC26.1-1.5.0` was tried and *increased*
  diagnostics; it was reverted. Changing a dependency needs evidence (javap diff, error-count comparison).
- To update a vendored artifact: copy jar + pom + `.module` (if the library publishes one) into the matching
  `deps/maven/<group path>/<artifact>/<version>/` directory. No sources jars, no Fabric/`-common` artifacts
  (the neoforge jars already contain the common classes), no `maven-metadata.xml` (exact versions do not need it).
- `mavenLocal()` is opt-in only: `-PuseMavenLocal`. The build must never need `~/.m2`.

## Working rules

- **No destructive git**: no `reset --hard`, `clean`, force-push, mass `checkout`/`revert`, history rewriting.
- Work on the assigned branch (`cloud/create-26.1.2-prep` unless told otherwise). Small, coherent commits.
- **Do not hide compiler errors** by downgrading or changing dependency versions, deleting code, or excluding
  sources without evidence and a note in `docs/PORT_STATE.md`.
- **Classify before fixing.** Run the census, pick a systemic family (shared type, facade, capability API,
  datagen provider, serialization contract, rendering abstraction), fix it coherently. No random
  one-error-at-a-time edits.
- **Read the real API.** When a signature is uncertain, inspect the resolved jars (`javap -cp <jar>`, or the
  NeoForge/Minecraft sources jars in the Gradle cache) instead of guessing. The decompiled Minecraft jar lives in
  the isolated Gradle cache; `find /tmp/create-cloud-gradle-home -name '*minecraft*' -path '*neoform*'`.
- **Preserve existing compatibility facades/adapters** (e.g. `foundation/utility/ValueIo`, `NbtStacks`,
  `foundation/data/CreateBlockStateModels`, `CreateOrientation`, `foundation/model/BlockModelLayers`,
  `foundation/gui/WindowLayout`). Extend them rather than bypass them; do not delete them because upstream differs.
- Never overwrite local migrations with upstream files wholesale.
- **Never commit generated/runtime/log files**: `build/`, `run/`, `logs/`, `*.log`, crash reports,
  `src/generated/` churn from an unintended datagen run.

## Every work round ends with evidence

Record in `docs/CLOUD_SESSION_HANDOFF.md` (and the numbers in `docs/PORT_STATE.md`):

1. commands run
2. compile result
3. error count and change (raw and unique, before → after)
4. files changed / commits
5. remaining blockers and the recommended next batch
