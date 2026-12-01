/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/** The thread an event fires on ({@link EventContract#thread()}). */
@Experimental(since = "0.2.0")
public enum EventThread {
    /** The game's main thread (client ticks, frames, input, screens). Almost every event. */
    GAME,
    /**
     * The network thread, as the packet arrives: do not touch the world or the screens from here
     * (hand the work to the game thread with {@code Tasks}).
     */
    NETWORK,
    /**
     * The chunk build threads, several at the same time: the listener must be thread-safe, must not
     * allocate per call and must not touch anything but the event and its own immutable data.
     */
    CHUNK_BUILD,
    /** The Loader's shutdown thread, while the game exits. */
    SHUTDOWN
}
