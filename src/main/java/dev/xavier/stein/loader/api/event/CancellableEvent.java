/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/**
 * An event a listener can cancel. What "cancel" means is written in each event's class comment;
 * whether the listeners after the one that cancels still see the event depends on the event's
 * chaining ({@link EventContract#chain()}): with {@link Chain#ALL} they do, and can see that it was
 * cancelled; with {@link Chain#CHAIN} and {@link Chain#FIRST_WINS} they do not.
 */
@Experimental(since = "0.2.0")
public abstract class CancellableEvent extends Event {

    CancellableEvent() {}

    /** Cancels the event (see the event's class comment for what that does). */
    public final void cancel() {
        cancelled = true;
    }

    /** Whether a listener before this one (or this one) cancelled the event. */
    public final boolean isCancelled() {
        return cancelled;
    }
}
