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
 * The game is about to use a wheel turn while playing (the hotbar slot, the spectator's speed).
 * Cancelled, the game sees no turn; the rest of the mouse event goes on. The Lens zoom uses it.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class MouseWheel extends CancellableEvent {

    static final Point<MouseWheel> POINT =
            new Point<>(
                    MouseWheel.class, MouseWheel::new, Point.OWNED, Profiler.Phase.INPUT.ordinal());

    int wheel;

    MouseWheel() {}

    void set(int wheel) {
        this.wheel = wheel;
    }

    /** Returns the turn: positive up, negative down. */
    public int wheel() {
        return wheel;
    }
}
