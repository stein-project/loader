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
 * The view is about to bob with the player's steps this frame (the option is on). Cancelled, it
 * does not (world and hand).
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class ViewBobbing extends CancellableEvent {

    static final Point<ViewBobbing> POINT =
            new Point<>(ViewBobbing.class, ViewBobbing::new, 0, Profiler.Phase.HOOKS.ordinal());

    ViewBobbing() {}
}
