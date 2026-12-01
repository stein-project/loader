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
 * A click on an inventory slot (PlayerControllerMP.windowClick, the player's and a mod's), before
 * the server. Cancelled, nothing happens.
 *
 * <p>Replaces {@code SteinMod.onWindowClick}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class WindowClick extends CancellableEvent {

    static final Point<WindowClick> POINT =
            new Point<>(
                    WindowClick.class,
                    WindowClick::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    int windowId;
    int slot;
    int button;
    int mode;

    WindowClick() {}

    void set(int windowId, int slot, int button, int mode) {
        this.windowId = windowId;
        this.slot = slot;
        this.button = button;
        this.mode = mode;
    }

    /** Returns the window (0: the player's inventory). */
    public int windowId() {
        return windowId;
    }

    /** Returns the slot number (-999: outside the window). */
    public int slot() {
        return slot;
    }

    /** Returns the mouse button or the hotbar key. */
    public int button() {
        return button;
    }

    /**
     * Returns the click mode (0 click, 1 shift, 2 hotbar key, 3 middle, 4 drop, 5 drag, 6 double).
     */
    public int mode() {
        return mode;
    }
}
