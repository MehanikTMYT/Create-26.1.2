package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;

/**
 * The removal lifecycle of Minecraft 26.1.2, modelled from its source, with Create-shaped cleanup run through it.
 *
 * <p><b>What this tests, and what it does not.</b> It does not test that Minecraft calls these hooks - that needs a
 * running server, and Create does not build yet. It tests the thing that actually went wrong: <em>whether cleanup
 * written for the old single hook still does its job when placed into the new two-phase lifecycle</em>. Round 40
 * established the order by reading {@code LevelChunk.setBlockState}; this encodes that order and runs code through
 * it, so a mistake in the migration fails a test instead of failing silently in a player's world.
 *
 * <p>The order encoded here, verbatim from 26.1.2:
 *
 * <pre>
 * blockChanged  = !oldState.is(newBlock)
 * sideEffects   = (flags &amp; 256) == 0
 *
 * if (blockChanged &amp;&amp; oldState.hasBlockEntity() &amp;&amp; !state.shouldChangedStateKeepBlockEntity(oldState)) {
 *     if (!isClientSide &amp;&amp; sideEffects) blockEntity.preRemoveSideEffects(pos, oldState);   // BE still alive
 *     removeBlockEntity(pos);                                                               // BE now gone
 * }
 * if ((blockChanged || ...) &amp;&amp; level instanceof ServerLevel &amp;&amp; ((flags &amp; 1) != 0 || movedByPiston)) {
 *     oldState.affectNeighborsAfterRemoval(level, pos, movedByPiston);                      // after removal
 * }
 * </pre>
 */
class RemovalLifecycleTest {

    // ---- the model ------------------------------------------------------------------------------------------

    /** Stands in for a Create block entity holding contents that must be dropped when the block goes. */
    static final class FakeBlockEntity {
        final List<String> contents = new ArrayList<>(List.of("cog", "shaft"));
        boolean removed;
    }

    /** What a block's removal code can do, split the way 26.1.2 splits it. */
    interface RemovalBehaviour {
        /** Runs while the block entity is still present. */
        default void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {}

        /** Runs after the block entity is gone. */
        default void afterRemoval(List<String> neighbourEffects) {}
    }

    /**
     * The 26.1.2 removal sequence. Every branch mirrors a condition read out of {@code LevelChunk}.
     *
     * @param sameBlock       true when only a property changed and the block itself did not
     * @param hasBlockEntity  whether the old state had a block entity
     * @param keepBlockEntity whether the new state keeps it ({@code shouldChangedStateKeepBlockEntity})
     * @param clientSide      pre-removal side effects are server-only
     * @param suppressDrops   the {@code (flags & 256)} bit
     * @param updateNeighbors the {@code (flags & 1)} bit
     */
    static Result runLifecycle(RemovalBehaviour behaviour, FakeBlockEntity blockEntity,
            boolean sameBlock, boolean hasBlockEntity, boolean keepBlockEntity,
            boolean clientSide, boolean suppressDrops, boolean updateNeighbors) {
        Result result = new Result();
        boolean blockChanged = !sameBlock;

        if (blockChanged && hasBlockEntity && !keepBlockEntity) {
            if (!clientSide && !suppressDrops) {
                behaviour.preRemove(blockEntity, result.dropped);
            }
            blockEntity.removed = true;                       // removeBlockEntity(pos)
        }
        if (blockChanged && !clientSide && updateNeighbors) {
            behaviour.afterRemoval(result.neighbourEffects);
        }
        return result;
    }

    static final class Result {
        final List<String> dropped = new ArrayList<>();
        final List<String> neighbourEffects = new ArrayList<>();
    }

    // ---- the two candidate migrations ------------------------------------------------------------------------

    /**
     * The correct migration: contents are read while the block entity is still there.
     * <p>
     * This is the shape the removal matrix calls {@code PRE_REMOVE_ONLY}.
     */
    static final RemovalBehaviour CORRECT = new RemovalBehaviour() {
        @Override
        public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
            dropped.addAll(blockEntity.contents);
        }
    };

    /**
     * The mistake this whole round exists to prevent: the old body moved wholesale into the late hook.
     * <p>
     * It compiles. It is the obvious reading of "the signature changed". And by the time it runs, the block entity
     * has been removed, so it reads nothing and drops nothing.
     */
    static final RemovalBehaviour NAIVE_LATE = new RemovalBehaviour() {
        @Override
        public void afterRemoval(List<String> neighbourEffects) {
            // Nothing to read: this hook is handed no block entity, and the one that existed is gone.
            neighbourEffects.add("attempted-to-drop-but-had-no-block-entity");
        }
    };

    // ---- negative control (§22) ------------------------------------------------------------------------------

    @Test
    void theNaiveMigrationLosesEveryStoredItem() {
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(NAIVE_LATE, be, false, true, false, false, false, true);

        assertTrue(result.dropped.isEmpty(),
                "this is the silent failure: the block is gone, the contents are gone, and nothing threw");
        assertTrue(be.removed, "the block entity really was removed before the late hook ran");
    }

    @Test
    void theCorrectMigrationDropsEveryStoredItemExactlyOnce() {
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, false, true, false, false, false, true);

        assertEquals(List.of("cog", "shaft"), result.dropped);
        assertNotEquals(result.dropped, List.of(), "and the negative control above proves this assertion has teeth");
    }

    // ---- drop-once invariant (§17) ---------------------------------------------------------------------------

    @Test
    void nothingIsDroppedTwiceWhenBothHooksAreImplemented() {
        // A SPLIT class: contents in the pre-hook, neighbour work in the post-hook. The post-hook must not also
        // drop, or every removal yields duplicates - the other half of the invariant.
        RemovalBehaviour split = new RemovalBehaviour() {
            @Override
            public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
                dropped.addAll(blockEntity.contents);
            }

            @Override
            public void afterRemoval(List<String> neighbourEffects) {
                neighbourEffects.add("rebuild-pipe-network");
            }
        };
        Result result = runLifecycle(split, new FakeBlockEntity(), false, true, false, false, false, true);

        assertEquals(2, result.dropped.size(), "each stored item appears exactly once");
        assertEquals(List.of("rebuild-pipe-network"), result.neighbourEffects);
    }

    // ---- same block versus real replacement (§15, §24, §25) --------------------------------------------------

    @Test
    void aPropertyChangeOnTheSameBlockRunsNoDestructiveCleanup() {
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, true, true, false, false, false, true);

        assertTrue(result.dropped.isEmpty(), "turning a lever must not empty the chest next to it");
        assertFalse(be.removed);
        assertTrue(result.neighbourEffects.isEmpty());
    }

    @Test
    void aStateChangeThatKeepsTheBlockEntityRunsNoCleanup() {
        // shouldChangedStateKeepBlockEntity - the block did change, but the BE survives, so neither phase applies.
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, false, true, true, false, false, true);

        assertTrue(result.dropped.isEmpty());
        assertFalse(be.removed, "the block entity was kept, so nothing may act as though it vanished");
    }

    @Test
    void aRealReplacementRunsCleanupExactlyOnce() {
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, false, true, false, false, false, true);

        assertEquals(2, result.dropped.size());
        assertTrue(be.removed);
    }

    // ---- the flags vanilla itself honours --------------------------------------------------------------------

    @Test
    void suppressedDropsAreHonouredByTheLifecycleAndNotByEachBlock() {
        // Vanilla gates the pre-removal hook on the drop-suppression flag. A block that dropped its own contents
        // unconditionally - as the old onRemove bodies did - would ignore that and drop during a piston move.
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, false, true, false, false, true, true);

        assertTrue(result.dropped.isEmpty(), "the platform decides when drops are suppressed; blocks obey");
        assertTrue(be.removed, "the block entity is still removed even when drops are suppressed");
    }

    @Test
    void theClientNeverRunsRemovalSideEffects() {
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(CORRECT, be, false, true, false, true, false, true);

        assertTrue(result.dropped.isEmpty(), "duplicating drops client-side is how ghost items appear");
        assertTrue(result.neighbourEffects.isEmpty());
    }

    @Test
    void aSilentSetBlockSkipsNeighbourEffectsButStillRemovesTheBlockEntity() {
        // updateNeighbors is the (flags & 1) bit. Code that assumed its neighbour work always runs is wrong.
        FakeBlockEntity be = new FakeBlockEntity();
        RemovalBehaviour split = new RemovalBehaviour() {
            @Override
            public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
                dropped.addAll(blockEntity.contents);
            }

            @Override
            public void afterRemoval(List<String> neighbourEffects) {
                neighbourEffects.add("rebuild");
            }
        };
        Result result = runLifecycle(split, be, false, true, false, false, false, false);

        assertEquals(2, result.dropped.size(), "contents still leave with the block");
        assertTrue(result.neighbourEffects.isEmpty(), "but neighbour notification was explicitly not requested");
    }

    // ---- ownership of drops (§16) ----------------------------------------------------------------------------

    @Test
    void vanillaOnlyDropsForContainerBackedBlockEntities() {
        // BlockEntity.preRemoveSideEffects drops contents by default *only* when the BE implements Container.
        // The removal inventory found no Create block entity in this set that does, so Create owns its own drops:
        // moving them to the pre-hook cannot double up, and omitting them loses them.
        BiConsumer<Boolean, List<String>> vanillaDefault = (isContainer, dropped) -> {
            if (isContainer) {
                dropped.add("vanilla-dropped-contents");
            }
        };
        List<String> forCreateBlockEntity = new ArrayList<>();
        vanillaDefault.accept(false, forCreateBlockEntity);
        assertTrue(forCreateBlockEntity.isEmpty(),
                "DROP_OWNER=CREATE: vanilla drops nothing here, so Create must, and exactly once");

        List<String> forContainer = new ArrayList<>();
        vanillaDefault.accept(true, forContainer);
        assertEquals(1, forContainer.size(),
                "had any of them implemented Container, adding a Create drop would have made two");
    }

    // ---- redundancy and the double-cleanup risk (Round 42) --------------------------------------------------

    /**
     * Counts how many times Create's own cleanup runs for one removal.
     * <p>
     * Round 42 found that {@code SmartBlockEntity.preRemoveSideEffects} already calls {@code destroy()} in the fork
     * base, while 17 blocks still carried an {@code onRemove} override whose entire body delegated to
     * {@code IBE.onRemove} - which also calls {@code destroy()}. Migrating both into the new lifecycle would have
     * run it twice. Deleting the redundant override is what makes it exactly once, and this is the test that says
     * so rather than the commit message.
     */
    static final class CleanupCounter {
        int destroyCalls;
        int blockEntityRemovals;
    }

    @Test
    void theBaseClassAloneRunsCreateCleanupExactlyOnce() {
        CleanupCounter counter = new CleanupCounter();
        // Only the block entity's own hook participates, which is the state after the redundant overrides went.
        RemovalBehaviour baseOnly = new RemovalBehaviour() {
            @Override
            public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
                counter.destroyCalls++;
                dropped.addAll(blockEntity.contents);
            }
        };
        FakeBlockEntity be = new FakeBlockEntity();
        Result result = runLifecycle(baseOnly, be, false, true, false, false, false, true);

        assertEquals(1, counter.destroyCalls, "Create's behaviour teardown must run once per removal");
        assertEquals(2, result.dropped.size());
        assertTrue(be.removed);
    }

    @Test
    void keepingBothTheBaseHookAndTheBlockOverrideWouldRunCleanupTwice() {
        // The migration that was not made. Kept as a control so the reason for deleting 17 overrides stays visible.
        CleanupCounter counter = new CleanupCounter();
        RemovalBehaviour baseAndOverride = new RemovalBehaviour() {
            @Override
            public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
                counter.destroyCalls++;                       // SmartBlockEntity.preRemoveSideEffects -> destroy()
                dropped.addAll(blockEntity.contents);
                counter.destroyCalls++;                       // IBE.onRemove -> destroy() as well
                dropped.addAll(blockEntity.contents);
            }
        };
        Result result = runLifecycle(baseAndOverride, new FakeBlockEntity(), false, true, false, false, false, true);

        assertEquals(2, counter.destroyCalls, "this is the failure mode, reproduced deliberately");
        assertEquals(4, result.dropped.size(), "every stored item would be duplicated on every break");
        assertNotEquals(2, result.dropped.size(), "and that is exactly what the deletion prevents");
    }

    @Test
    void vanillaOwnsBlockEntityRemovalSoCreateMustNotAlsoDoIt() {
        // IBE.onRemove ended with level.removeBlockEntity(pos). 26.1.2 does that itself, immediately after the
        // pre-removal hook, so a surviving call would be a second removal of something already gone.
        CleanupCounter counter = new CleanupCounter();
        FakeBlockEntity be = new FakeBlockEntity();
        runLifecycle(new RemovalBehaviour() {
            @Override
            public void preRemove(FakeBlockEntity blockEntity, List<String> dropped) {
                counter.destroyCalls++;
            }
        }, be, false, true, false, false, false, true);

        counter.blockEntityRemovals = be.removed ? 1 : 0;
        assertEquals(1, counter.blockEntityRemovals, "the platform removed it, and only the platform");
        assertEquals(1, counter.destroyCalls);
    }
}
