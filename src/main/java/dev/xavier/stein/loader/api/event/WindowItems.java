/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

/**
 * The server sent every item of a window (S30), already applied.
 *
 * <p>Replaces {@code SteinMod.onWindowItems}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class WindowItems extends Event {

    static final Point<WindowItems> POINT =
            new Point<>(
                    WindowItems.class,
                    WindowItems::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    int windowId;

    WindowItems() {}

    void set(int windowId) {
        this.windowId = windowId;
    }

    /** Returns the window. */
    public int windowId() {
        return windowId;
    }
}
