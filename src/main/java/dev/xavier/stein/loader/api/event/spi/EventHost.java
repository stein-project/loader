/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event.spi;

import dev.xavier.stein.loader.api.Experimental;

/**
 * The Loader's side of the event dispatcher: who owns a listener, its accounting and the game's
 * hook flags.
 *
 * <p><b>Not for mods.</b> The Loader installs its own with {@link EventBus#host}; the defaults are
 * what runs without it (the unit tests): nobody owns anything and nothing is measured.
 */
@Experimental(since = "0.2.0")
public interface EventHost {

    /** A point's listeners belong to their mod while they run (what they register is theirs). */
    int OWNED = 1;

    /** A point whose listeners' time always counts for their mod (F3), not only when profiling. */
    int TIMED = 2;

    /** A point whose every listener draws in a render session of its own. */
    int SESSION = 4;

    /** A point whose listeners' drawing counts for their mod in the profiler. */
    int DRAWS = 8;

    /** The owner of a listener registered now from this class: an index of the Loader's, or -1. */
    default int ownerOf(Class<?> caller) {
        return -1;
    }

    /** The owner's mod id ("" for none). */
    default String ownerId(int owner) {
        return "";
    }

    /** The owner's priority (steinmod.json). */
    default int priority(int owner) {
        return 1000;
    }

    /** Whether the profiler measures now (every point then times its listeners). */
    default boolean profiling() {
        return false;
    }

    /**
     * Before a listener of a point with flags (or while profiling), on the game thread: the
     * listener's owner (-1 for none) becomes the running one.
     *
     * @return the start time to hand back to {@link #exit}
     */
    default long enter(int owner, int flags) {
        return 0L;
    }

    /** After that listener. */
    default void exit(int owner, int flags, int profilerPhase, long start) {}

    /**
     * Before the first listener of such a firing (game thread): the accounting state to give back
     * at its end, so a firing nested in a listener leaves the outer listener's owner in place.
     */
    default long save() {
        return 0L;
    }

    /** After the last listener of such a firing, with what {@link #save} returned. */
    default void done(int flags, long saved) {}

    /** A listener threw (the first few times per listener). */
    default void failed(int owner, String event, Object listener, Throwable error) {}

    /** A point got its first active listener or lost its last one (the game's hook flags). */
    default void wanted(Class<?> type, boolean any) {}
}
