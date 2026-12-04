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
 * The selected hotbar slot changed (number keys, the wheel, a mod), right before the game tells the
 * server (PlayerControllerMP.syncCurrentPlayItem, every tick and before each click). Change the
 * slot, or cancel to go back to {@link #previous()}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class HotbarSelect extends CancellableEvent {

    static final Point<HotbarSelect> POINT =
            new Point<>(
                    HotbarSelect.class,
                    HotbarSelect::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    int previous;
    int slot;

    HotbarSelect() {}

    void set(int previous, int slot) {
        this.previous = previous;
        this.slot = slot;
    }

    /** Returns the slot the server knows (0 to 8). */
    public int previous() {
        return previous;
    }

    /** Returns the slot selected now (0 to 8). */
    public int slot() {
        return slot;
    }

    /** Sets the slot selected now (0 to 8). */
    public void slot(int slot) {
        this.slot = slot;
    }
}
