# QA notes (working log, session 1, world "Create QA 1")

## State
- HEAD fac44fe25 on cloud/create-26.1.2-prep (successor of port/26.1.2 WIP via 64ca412b6; local port/26.1.2 = stale a5a3ad8ee).
- Tree clean at start; snapshot ../create-pre-final-client-qa.patch = empty (sha256 e3b0c442...).

## Baseline gates (before fixes)
- compileJava --rerun-tasks: OK, 0 errors. serializationTest --rerun-tasks: OK 143/143. build: OK.
- runGameTestServer: CRASH (TestFluids.thresholdSwitch: air instead of valve -> IllegalArgumentException kills server).

## Fixes so far (uncommitted)
1. CreateGameTestHelper: absolutePos/relativePos/absoluteVec/relativeVec shift Y by 1 (1.21 origin = structure block below the template; 26.1 = template corner).
2. RecipeData.result / ProcessingRecipe.assemble: EMPTY for fluid-only processing recipes (1.21 getResultItem semantics). Was: server crash "Processing recipe has no item result" from a mixer with a fluid-only basin recipe (real gameplay crash).
3. CreateTestFunction: rethrow the test body's own exception instead of InvocationTargetException (reporting only).
- After 1+2: GameTests run to completion: 65 tests, 29-30 required fail (see logs).

## Manual gameplay checks (world Create QA 1, commands + /data get)
- Creative motor -> shaft -> cogwheel -> shaft -> gearbox -> millstone (hopper wheat): PASS (flour + seeds, 16 rpm network).
- Mechanical press over depot (iron ingot -> sheet): PASS.
- Mixer + basin, andesite + nugget -> andesite alloy: PASS (needs >=30 rpm, as upstream MEDIUM speed).
- Mixer with fluid ingredient: dirt + 250 mB water -> mud: PASS (water 1000 -> 500 for 2 mud).
- Press over basin (auto packing 3x3): 9 iron -> iron block, 9 gold -> gold block: PASS.
- Blaze burner: smouldering (no fuel) brass NOT produced (correct); kindled -> brass (4); seething -> lava_from_cobble (superheated) 100 mB from 2 cobble (50/cobble): PASS.
- Burner fuel: hand right-click charcoal PASS; mechanical arm depot->burner PASS; hopper/chute do not fuel (upstream has no item capability on the burner; chute drops the item) = original behaviour.
- Deployer: rotation from side shaft works; HeldItem via NBT not applied for an existing BE (fake player), fresh setblock NBT also empty -> needs a hand check.
- Mechanical saw (facing up): oak log -> stripped log: PASS. Mechanical drill: stone -> cobblestone item: PASS.
- Steam: fluid tank 1x1x8 + pump (256 rpm) from water + blaze burner + steam engine + shaft:
  smouldering -> passive, EnginePower 0.125, 16 rpm; kindled -> level 1, 64 rpm; seething -> ActiveHeat 2, single engine 64 rpm (efficiency capped at 1 per engine). PASS.
  1x1x3 tank -> level 0 (size/4) = original; creative fluid tank is not accepted by SteamEngineBlockEntity.isValid (FLUID_TANK only) = original.

## Session 2-5 (world "New World (8)")
- REAL BUG FIXED: client crash "Missing elements in vertex: UV1, Normal" (Catnip SuperByteBuffer writes BLOCK-format
  vertices; Create submits them to entity-format types: item partials, Sheets.cutoutBlockSheet, ITEM_GLOWING on
  ENTITY_SNIPPET). Repro: recipe toast / hotbar icon of a custom-rendered item. Fix: foundation/render/
  BlockToEntityVertexConsumer (overlay NO_OVERLAY + geometric quad normal, sign by pose determinant) in
  SuperBufferSubmit and GuiScene.buffer. After fix: wrench, goggles, extendo grip, potato cannon, linked controller,
  symmetry wand, worldshaper, sand paper render in hotbar/hand/toasts, no crash.
- REAL BUG FIXED: partial models rejected ("contains sprites from outside of supported atlas"): wrench gear, package
  boxes + rigging, rare packages, cardboard sword in hand, linked controller powered -> missing-model (purple) wrench.
  Fix: atlases/blocks.json += create:item/wrench, item/cardboard_sword_in_hand, item/linked_controller_powered,
  directory item/package. Verified after F3+T: wrench renders, no "Rejecting" lines. Side effect: vanilla WARN
  "Duplicate sprite ... will be rejected in a future version" (same as earlier goggles/extendo singles).
- Belts: placed with belt connector by player: run 32 rpm, render, survive save/relaunch; item dropped on belt is
  inserted (ItemHandlerBeltSegment, remainder empty) and transported; at the end ejected in front of a non-solid
  chest (upstream semantics: belt does not insert into chests; wall funnel facing belt not a direct input -
  FunnelBlockEntity.supportsDirectBeltInput requires facing UP, identical to upstream).
  "Belt breaks when a block is placed next to its end" = my input artifact: holding right-click repeated the use and
  BeltSlicer extended the belt by 1-2 segments; the 'neighbour' block then replaced a belt segment.
- Client process died once without crash report (14:31, no hs_err; host has 11 GB with a 4 GB PZ server) -> clients
  now started with setsid nohup.
- OPERATOR INCIDENT: keyboard navigation hit "Open Mods Folder" (opened caja on :99); my pkill -f "caja|..." also
  killed the user's LXQt desktop pcmanfm-qt (:0). Restarted it with the LXQt session environment (PID 1729389).

## UI / EMI (sessions 5-6)
- Screens PASS (text, labels, buttons, tooltip on hover): List Filter, Attribute Filter, Package Filter, Train Schedule,
  Clipboard, Wand of Symmetry (+hover tooltip), Creative Worldshaper, Linked Controller, Brown Toolbox, Schematic Table,
  Schematicannon, Sequenced Gearshift, Redstone Requester, Threshold Switch (target chest -> "≥ 1 Items"/"≤ 0", tooltip),
  Elevator Contact, Crafting Blueprint, in-game Create menu. Toolbox/Schematicannon top edge clipped by the 854x480
  window at GUI scale 2 (window-size artefact; recheck at a larger window).
- Not opened: Stock Ticker (needs a seated keeper - original behaviour), Display Link (needs a valid target first -
  original: "display_link.invalid"), Frogport (no screen on plain right-click).
- REAL BUG FIXED: placing a Crafting Blueprint crashed the client: "BlueprintEntity has not defined synched data value 8"
  (26.1 HangingEntity direction is synched data; BlueprintEntity.defineSynchedData was empty). Fix: call super.
  Verified: blueprint placed, screen opens.
- REAL BUG FIXED (my EMI integration from the previous round): ghost drag-and-drop into filters did nothing - EMI matches
  drag-drop handlers by exact screen class; the plugin registered AbstractFilterScreen. Now FilterScreen,
  AttributeFilterScreen, PackageFilterScreen. Verified: EMI index -> List Filter slot keeps the item.
- EMI drag-drop into Linked Controller frequency slot: PASS. EMI recipe transfer (+ / Fill Recipe) into Crafting
  Blueprint: PASS (2x2 stripped oak log -> 3 stripped oak wood filled in).
- Stock keeper transfer: NOT TESTED (needs stock network + seated keeper).

## Sessions 7-13 (2026-10-03)
- REAL BUG FIXED: NPE ValueSettingsClient.showHoverTip (hover over any value-setting slot, e.g. motor): CreateClient static
  handler cached Minecraft.getInstance() at mod construction (null in 26.1). Now looked up on use.
- REAL BUG FIXED (dependency): Flywheel 1.0.6-mc26.1 crashed on any moving contraption (IllegalClassLoadError,
  mixin target "SkyLightSectionStorage.SkyDataLayerStorageMap" instead of "$"). Rebuilt Flywheel from IThundxr/Flywheel@211c2f0
  + deps/flywheel-1.0.6-mc26.1-qa-fix.patch (mixin target + AT path META-INF/accesstransformer.cfg). Only 2 files differ
  from the old jar; api jar identical. New jar sha256 1378421b5802bcaae823a89989bf80f9cf3f0a12a0be26334705c7c0d9e2f55c;
  .module hashes/size updated.
- Bearing contraption: assembles, rotates (Angle advancing, screenshots 82/83). Piston + drill: moves, drill breaks stone
  (cobblestone dropped), structure stops at obstacle. PASS.
- REAL BUG FIXED: crash "Missing elements in vertex: LineWidth" when looking at a track (TrackBlockOutline) - 26.1 lines
  vertices need LineWidth. foundation/render/LineWidthVertexConsumer wraps the 3 lines() consumers (BlockOutlines,
  TrackBlockOutline, ChainConveyorInteractionHandler) with the window's appropriateLineWidth (as vanilla).
- REAL BUG FIXED: EditBox text colours alpha-less (StationScreen name, StockKeeper search/address, etc. invisible) ->
  LegacyTextColor.adjust on setTextColor (11 sites).
- REAL BUG FIXED (family "Optional getters in Object contexts"): CompoundTag.getInt/getString return Optional in 26.1;
  where the result went to an Object parameter the code compiled but was wrong:
  TrackGraph.read (Map.get(Optional) -> null -> NPE -> whole railway saved data dropped on load = all tracks/trains/stations
  lost after reopening a world), HauntedBellMovementBehaviour (ClassCastException), AccumulatedItemCountDisplaySource
  ("Optional[5]" on displays), SchematicAndQuillItem + CreateNBTProcessors (equals always false), ToolboxHandler
  (isEmpty on Optional). Verified: rail graph persists across Save&Quit/reopen (no load error, RailGraphs=1).
- Station UI opens and Train Assembly screen works in the session the station is placed; assembly attempts gave correct
  validation messages (frontmost bogey / nothing attached).
- OPEN: after reopening the world the station screen does not open (client has no GlobalStation; server data OK).
  Suspect client graph sync on login. CarriageContraption still has TMPDIAG logging (remove before commit).
- Train movement / bogey rendering on a moving train / Flywheel-off fallback: NOT TESTED yet.
- QA paused 2026-10-03 for the roadmap/fork task requested by the user.
- 2026-10-03 session14/15: station-after-reopen NOT reproducible on clean data. New stations (setblock and item-placed)
  open and keep their name after Save&Quit/reopen. The old 61,56,10 station is orphaned: BE id 71969ce9 has no graph
  point (graph has b22f351e) - legacy damage from the pre-fix TrackGraph data-loss bug, not a current defect.
- OPEN: "Create new Train" button on the station screen does nothing under xdotool: newTrainButton active, ortho=true,
  imminent=null, but the callback is never invoked (TMPDIAG). Other IconButtons worked earlier; to confirm by hand.
- Train QA stopped at the user's request ("Перестань тратить токены на поезд"); manual checklist: MANUAL_CHECKLIST_RU.md. All TMPDIAG removed,
  compile green.
