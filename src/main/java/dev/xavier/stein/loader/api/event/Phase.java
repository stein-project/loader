/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/** When an event fires relative to the game's own action ({@link EventContract#phase()}). */
@Experimental(since = "0.2.0")
public enum Phase {
    /** Before the game acts: the listener can usually change or stop what happens. */
    PRE,
    /** After the game acted: what happened is final; the listener observes or draws. */
    POST,
    /** A notice or a value asked at one moment, with no before and after. */
    AT
}
