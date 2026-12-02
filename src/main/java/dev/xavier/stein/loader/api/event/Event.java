/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/**
 * The base of every typed event: one class per point in the game ({@link FovCompute}, {@link
 * ScreenOpen}, {@link ChatReceived}...), each with a fixed contract declared by {@link
 * EventContract}: its phase, what a listener may do, how the listeners are chained and on which
 * thread it fires.
 *
 * <p>Listen with {@link Events#on(Class, EventListener)}. The event object is <b>reused</b>: the
 * Loader keeps one per point and fills it again for every firing, so keep it only for the duration
 * of the call (copy the values you need).
 */
@Experimental(since = "0.2.0")
public abstract class Event {

    /** Set by {@link CancellableEvent#cancel()}; read by the dispatcher after each listener. */
    boolean cancelled;

    Event() {}

    /**
     * Drops the references the firing filled in (the world, a chunk, an entity...), once the firing
     * ended: the reused event object keeps nothing alive between firings.
     */
    void clear() {}
}
