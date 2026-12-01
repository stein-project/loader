/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/** What a listener of an event may do ({@link EventContract#capabilities()}). */
@Experimental(since = "0.2.0")
public enum Capability {
    /** Read the event. Every event has it. */
    OBSERVE,
    /** Change a value the game goes on with (a field of view, a list of lines). */
    MODIFY,
    /** Hand the game another object in place of its own (a screen, a model, a sound). */
    REPLACE,
    /** Stop what the game was about to do ({@link CancellableEvent#cancel()}). */
    CANCEL,
    /** Draw with the Stein drawing API ({@code Render}, {@code WorldRender}) during the call. */
    DRAW
}
