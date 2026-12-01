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
 * The first-person hand and held item are about to be drawn. Cancelled, they are not (the overlays
 * of fire, water and a block in the face stay). To draw with the hand, use {@code WorldDraw} at the
 * AFTER_HAND layer.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class HandDraw extends CancellableEvent {

    static final Point<HandDraw> POINT =
            new Point<>(HandDraw.class, HandDraw::new, 0, Profiler.Phase.HOOKS.ordinal());

    float partialTicks;

    HandDraw() {}

    void set(float partialTicks) {
        this.partialTicks = partialTicks;
    }

    /** Returns the fraction of the tick. */
    public float partialTicks() {
        return partialTicks;
    }
}
