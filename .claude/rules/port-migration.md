# Port migration rules

- Before an edit batch: run `scripts/port-compile.sh`, read the census, choose ONE systemic family.
- Verify every replacement API against the resolved jars (`javap`) or the Minecraft/NeoForge sources in the
  Gradle cache. Do not invent method names from memory of older versions.
- Prefer a central adapter (in `foundation/`) when a removed API has more than ~3 call sites; migrate call sites to
  the adapter instead of copy-pasting the replacement logic.
- Keep semantics: when a 26.1 API cannot express the old behaviour, leave a `// PORT(26.1):` comment explaining the
  gap rather than silently dropping behaviour.
- Never delete a whole class/feature, `@Disabled`-style stub it out, or exclude it from the source set to reduce
  the error count, unless the port state doc records the decision and the reason.
- After a batch: re-run the census, record raw/unique before→after in `docs/PORT_STATE.md`, commit with the numbers
  in the message.
