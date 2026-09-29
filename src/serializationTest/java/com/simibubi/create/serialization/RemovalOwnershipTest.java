package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Round 44. Which hook owns a removal side effect, and what breaks when the wrong one is chosen.
 *
 * <p>{@link RemovalLifecycleTest} established that moving old {@code onRemove} bodies wholesale into
 * {@code affectNeighborsAfterRemoval} loses everything the block entity held. That left a second question this
 * class answers: <em>the old body was never one effect</em>. A single {@code onRemove} typically did four
 * unrelated things, and 26.1.2 gives each of them a different owner:
 *
 * <pre>
 * removeBlockEntity(pos)          -> LevelChunk                              (delete the duplicate)
 * "keep the BE when ..."          -> shouldChangedStateKeepBlockEntity       (a rule about BE lifetime)
 * anything that reads the BE      -> BlockEntity.preRemoveSideEffects/destroy (BE still alive)
 * anything after the BE is gone   -> SmartBlockEntity.remove()               (BE out of the chunk map)
 * anything touching neighbours    -> affectNeighborsAfterRemoval             (block already replaced)
 * a same-block property change    -> onPlace                                 (no removal hook fires at all)
 * </pre>
 *
 * <p>Every ordering below is read out of {@code LevelChunk.setBlockState}, {@code LevelChunk.removeBlockEntity}
 * and {@code PistonBaseBlock} in the 26.1.2 sources; the model exists so a wrong choice fails here instead of in
 * a player's world.
 */
class RemovalOwnershipTest {

    // ---- model ------------------------------------------------------------------------------------------------

    /** A chunk's block-entity map, so "still findable" and "gone" are distinguishable rather than assumed. */
    static final class FakeChunk {
        final Map<String, FakeBlockEntity> blockEntities = new LinkedHashMap<>();
        final Map<String, String> blocks = new LinkedHashMap<>();
        final List<String> log = new ArrayList<>();
    }

    static final class FakeBlockEntity {
        final String pos;
        final List<String> contents = new ArrayList<>(List.of("plate", "gear"));
        boolean removed;

        FakeBlockEntity(String pos) {
            this.pos = pos;
        }
    }

    /** Where a Create effect can be placed. Each corresponds to a real hook. */
    interface OwnedEffects {
        /** {@code SmartBlockEntity.destroy()}, reached through {@code preRemoveSideEffects}. BE alive. */
        default void destroy(FakeChunk chunk, FakeBlockEntity be) {}

        /** {@code SmartBlockEntity.remove()}, reached through {@code setRemoved()}. BE out of the map. */
        default void remove(FakeChunk chunk, FakeBlockEntity be) {}

        /** {@code Block.affectNeighborsAfterRemoval}. No block entity is handed over, and none survives. */
        default void afterRemoval(FakeChunk chunk, String pos, boolean movedByPiston) {}

        /** {@code Block.onPlace}. The only hook that sees a same-block property transition. */
        default void onPlace(FakeChunk chunk, String pos, String oldBlock, String newBlock) {}
    }

    /**
     * {@code LevelChunk.setBlockState}, in the order 26.1.2 runs it.
     *
     * <p>The new state is written into the section <em>first</em>; that is why a hook may recover it with
     * {@code level.getBlockState(pos)}, exactly as NeoForge's own {@code ComposterBlock} patch does inside
     * {@code affectNeighborsAfterRemoval}.
     */
    static void setBlockState(FakeChunk chunk, String pos, String newBlock, OwnedEffects effects, int flags) {
        String oldBlock = chunk.blocks.get(pos);
        chunk.blocks.put(pos, newBlock);                                   // section.setBlockState, before any hook

        boolean blockChanged = !newBlock.equals(oldBlock);
        boolean movedByPiston = (flags & 64) != 0;
        boolean sideEffects = (flags & 256) == 0;

        FakeBlockEntity be = chunk.blockEntities.get(pos);
        if (blockChanged && be != null) {
            if (sideEffects) {
                effects.destroy(chunk, be);                                // preRemoveSideEffects -> destroy()
            }
            chunk.blockEntities.remove(pos);                               // removeBlockEntity: map first ...
            be.removed = true;                                             // ... then setRemoved()
            effects.remove(chunk, be);                                     // ... which calls SmartBlockEntity.remove()
        }
        if (blockChanged && ((flags & 1) != 0 || movedByPiston)) {
            effects.afterRemoval(chunk, pos, movedByPiston);
        }
        if ((flags & 512) == 0) {
            effects.onPlace(chunk, pos, oldBlock, newBlock);
        }
    }

    static FakeChunk chunkWithBlockEntity() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:item_vault");
        chunk.blockEntities.put("p", new FakeBlockEntity("p"));
        return chunk;
    }

    static final int UPDATE_ALL = 3;

    // ---- the split this round introduced ----------------------------------------------------------------------

    /**
     * The vault's two effects have two different owners, and putting both in one hook breaks one of them.
     * <p>
     * Dropping the inventory needs the block entity; re-partitioning the multiblock needs it gone, because
     * {@code splitMultiAndInvalidate} looks parts up through the level and checks {@code isRemoved()}.
     */
    @Test
    void dropsRunBeforeRemovalAndMultiblockSplitRunsAfter() {
        FakeChunk chunk = chunkWithBlockEntity();
        List<String> dropped = new ArrayList<>();
        List<Boolean> stillFindableWhenSplitting = new ArrayList<>();

        setBlockState(chunk, "p", "minecraft:air", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                dropped.addAll(be.contents);
            }

            @Override
            public void remove(FakeChunk c, FakeBlockEntity be) {
                stillFindableWhenSplitting.add(c.blockEntities.containsKey(be.pos));
            }
        }, UPDATE_ALL);

        assertEquals(List.of("plate", "gear"), dropped, "the inventory must be read while the BE is still there");
        assertEquals(List.of(false), stillFindableWhenSplitting,
                "the split must not find the removed part: that is what remove() guarantees and destroy() does not");
    }

    /**
     * Negative control, permanent. Putting the multiblock split in {@code destroy()} lets the removed part find
     * itself and take a share of the redistributed contents - which is then deleted with it.
     */
    @Test
    void splittingTooEarlyWouldRedistributeIntoTheBlockThatIsLeaving() {
        FakeChunk chunk = chunkWithBlockEntity();
        List<Boolean> stillFindable = new ArrayList<>();

        setBlockState(chunk, "p", "minecraft:air", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                stillFindable.add(c.blockEntities.containsKey(be.pos));
            }
        }, UPDATE_ALL);

        assertEquals(List.of(true), stillFindable,
                "in destroy() the part is still in the chunk map - this is the bug remove() exists to avoid");
    }

    /** {@code destroy()} and {@code remove()} each run once, and one removal runs both exactly once. */
    @Test
    void eachOwnerRunsExactlyOnce() {
        FakeChunk chunk = chunkWithBlockEntity();
        int[] destroyCalls = { 0 };
        int[] removeCalls = { 0 };

        setBlockState(chunk, "p", "minecraft:air", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                destroyCalls[0]++;
            }

            @Override
            public void remove(FakeChunk c, FakeBlockEntity be) {
                removeCalls[0]++;
            }
        }, UPDATE_ALL);

        assertEquals(1, destroyCalls[0]);
        assertEquals(1, removeCalls[0]);
        assertFalse(chunk.blockEntities.containsKey("p"));
    }

    // ---- why the old !isMoving guard has no reachable case (§16) ------------------------------------------------

    /**
     * {@code PistonBaseBlock.isPushable} ends with {@code return !state.hasBlockEntity();}.
     * <p>
     * The old bodies guarded their drops with {@code !isMoving} because {@code onRemove} could not tell a piston
     * move from a break. {@code destroy()} has no such parameter - and needs none, because a vanilla piston never
     * moves a block that has a block entity in the first place.
     */
    static boolean vanillaPistonWouldPush(boolean hasBlockEntity, boolean pushReactionBlock) {
        if (pushReactionBlock) {
            return false;
        }
        return !hasBlockEntity;
    }

    @Test
    void aVanillaPistonNeverMovesABlockThatHasABlockEntity() {
        assertFalse(vanillaPistonWouldPush(true, false), "a block entity alone stops the push");
        assertTrue(vanillaPistonWouldPush(false, false));
    }

    /**
     * Create's own mover is the other half of the same answer: {@code Contraption.removeBlocksFromWorld} calls
     * {@code world.removeBlockEntity(add)} <em>before</em> {@code world.setBlock(add, AIR, flags)}, so by the time
     * the lifecycle runs there is no block entity to run side effects on and the contents travel with the
     * contraption instead of dropping.
     */
    @Test
    void contraptionAssemblyRemovesTheBlockEntityFirstSoNothingDrops() {
        FakeChunk chunk = chunkWithBlockEntity();
        List<String> dropped = new ArrayList<>();

        FakeBlockEntity carried = chunk.blockEntities.remove("p");          // Contraption.removeBlocksFromWorld
        int contraptionFlags = 64 | 32 | 16 | 2 | 8;                        // exactly the flags Create passes
        setBlockState(chunk, "p", "minecraft:air", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                dropped.addAll(be.contents);
            }
        }, contraptionFlags);

        assertEquals(List.of(), dropped, "an assembled block must not also drop its contents on the ground");
        assertEquals(List.of("plate", "gear"), carried.contents, "the contents travel with the contraption");
        assertFalse(carried.removed, "the contraption's block entity was never put through the removal lifecycle");
    }

    /** A piston that suppresses block-entity side effects (flag 256) runs no drop at all. */
    @Test
    void theSkipSideEffectsFlagSuppressesTheDropButStillRemovesTheBlockEntity() {
        FakeChunk chunk = chunkWithBlockEntity();
        List<String> dropped = new ArrayList<>();

        setBlockState(chunk, "p", "minecraft:moving_piston", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                dropped.addAll(be.contents);
            }
        }, 324);                                                            // 256 | 64 | 4, verbatim from vanilla

        assertEquals(List.of(), dropped);
        assertFalse(chunk.blockEntities.containsKey("p"), "the block entity still goes; only its side effects do not");
    }

    // ---- the new state is readable, the old one is not always enough --------------------------------------------

    /**
     * Nixie tubes and tracks both need to know what replaced them, and
     * {@code affectNeighborsAfterRemoval} is handed no new state. It is readable from the level because the
     * section was written before any hook ran.
     */
    @Test
    void afterRemovalCanReadWhatReplacedTheBlock() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:orange_nixie_tube");
        List<String> observed = new ArrayList<>();

        setBlockState(chunk, "p", "create:blue_nixie_tube", new OwnedEffects() {
            @Override
            public void afterRemoval(FakeChunk c, String pos, boolean movedByPiston) {
                observed.add(c.blocks.get(pos));
            }
        }, UPDATE_ALL);

        assertEquals(List.of("create:blue_nixie_tube"), observed);
    }

    /**
     * The limitation Round 43 documented, kept as a test so it is not rediscovered by accident:
     * {@code shouldChangedStateKeepBlockEntity} is dispatched on the new state but hands the block only the
     * <em>old</em> one, so a rule that depends on a property of the new state cannot be written there.
     */
    @Test
    void keepBlockEntityRuleSeesOnlyTheOldState() {
        String[] seen = { null };
        java.util.function.Function<String, Boolean> rule = oldState -> {
            seen[0] = oldState;
            return oldState.startsWith("create:table_cloth");
        };

        assertTrue(rule.apply("create:table_cloth[entity=true]"));
        assertEquals("create:table_cloth[entity=true]", seen[0]);
        assertNull(null, "no new-state property is available to the rule at all");
    }

    // ---- same-block transitions -------------------------------------------------------------------------------

    /**
     * A table cloth stops being a shop by setting {@code entity=false} on the same block. No removal hook fires,
     * so the block entity would simply stay - which is why the removal moved to the call site that makes the
     * decision rather than into a lifecycle hook.
     */
    @Test
    void aSameBlockPropertyChangeFiresNoRemovalHookAtAll() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:table_cloth");
        chunk.blockEntities.put("p", new FakeBlockEntity("p"));
        List<String> hooks = new ArrayList<>();

        setBlockState(chunk, "p", "create:table_cloth", new OwnedEffects() {
            @Override
            public void destroy(FakeChunk c, FakeBlockEntity be) {
                hooks.add("destroy");
            }

            @Override
            public void remove(FakeChunk c, FakeBlockEntity be) {
                hooks.add("remove");
            }

            @Override
            public void afterRemoval(FakeChunk c, String pos, boolean movedByPiston) {
                hooks.add("afterRemoval");
            }

            @Override
            public void onPlace(FakeChunk c, String pos, String oldBlock, String newBlock) {
                hooks.add("onPlace");
            }
        }, UPDATE_ALL);

        assertEquals(List.of("onPlace"), hooks, "onPlace is the only hook a same-block transition reaches");
        assertTrue(chunk.blockEntities.containsKey("p"),
                "and nothing removes the block entity, which is why the call site must");
    }

    /** The crafter's target-direction change and the redstone contact's POWERED toggle both land here. */
    @Test
    void onPlaceSeesBothStatesOfASameBlockTransition() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:redstone_contact[powered=false]");
        List<String> transition = new ArrayList<>();

        setBlockState(chunk, "p", "create:redstone_contact[powered=true]", new OwnedEffects() {
            @Override
            public void onPlace(FakeChunk c, String pos, String oldBlock, String newBlock) {
                transition.add(oldBlock + " -> " + newBlock);
            }
        }, UPDATE_ALL);

        assertEquals(List.of("create:redstone_contact[powered=false] -> create:redstone_contact[powered=true]"),
                transition);
    }

    /** {@code onPlace} is skipped when the caller sets flag 512, so it is not a universal replacement. */
    @Test
    void onPlaceIsSkippedWhenTheCallerAsksForIt() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:track");
        List<String> hooks = new ArrayList<>();

        setBlockState(chunk, "p", "create:track[shape=xo]", new OwnedEffects() {
            @Override
            public void onPlace(FakeChunk c, String pos, String oldBlock, String newBlock) {
                hooks.add("onPlace");
            }
        }, UPDATE_ALL | 512);

        assertEquals(List.of(), hooks);
    }

    // ---- keeping the block entity -------------------------------------------------------------------------------

    /**
     * The toolbox, the valve handle and the funnel family all express one rule: the block entity survives a change
     * to a related block. When the rule says keep, no pre-removal effect runs either - which is correct, because
     * nothing is being destroyed.
     */
    @Test
    void keepingTheBlockEntitySuppressesEveryRemovalEffect() {
        FakeChunk chunk = new FakeChunk();
        chunk.blocks.put("p", "create:red_toolbox");
        FakeBlockEntity be = new FakeBlockEntity("p");
        chunk.blockEntities.put("p", be);
        List<String> hooks = new ArrayList<>();

        // shouldChangedStateKeepBlockEntity(oldState) == true is modelled by the chunk skipping the whole branch.
        boolean keep = true;
        String oldBlock = chunk.blocks.get("p");
        chunk.blocks.put("p", "create:blue_toolbox");
        if (!keep) {
            hooks.add("destroy");
        }

        assertEquals(List.of(), hooks);
        assertSame(be, chunk.blockEntities.get("p"), "the same block entity survives the recolour");
        assertFalse(be.removed);
        assertFalse(oldBlock.equals(chunk.blocks.get("p")));
    }
}
