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
 * A missed swing (aiming at nothing) is about to arm the game's click penalty: no attack for the
 * next ten ticks. Cancelled, there is no penalty.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class MissPenalty extends CancellableEvent {

    static final Point<MissPenalty> POINT =
            new Point<>(
                    MissPenalty.class,
                    MissPenalty::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    MissPenalty() {}
}
