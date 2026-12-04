/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/** How the listeners of an event are chained ({@link EventContract#chain()}). */
@Experimental(since = "0.2.0")
public enum Chain {
    /**
     * Every listener receives the event, even after one cancels it (the ones after can read {@link
     * CancellableEvent#isCancelled()}). Used for notices: everyone has the right to know.
     */
    ALL,
    /**
     * Each listener receives the value as the one before it left it, and the last value is what the
     * game uses. A cancel ends the chain: the listeners after it do not see the event.
     */
    CHAIN,
    /**
     * The first listener that decides (cancels, or takes the event for itself) ends it: the
     * listeners after it do not see the event.
     */
    FIRST_WINS
}
