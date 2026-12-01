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
 * Before each frame is rendered (EntityRenderer.updateCameraAndRender), in menus and loading
 * screens too. Runs every frame: answer quickly, without allocating.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, chain = Chain.ALL)
public final class FrameStart extends Event {

    static final Point<FrameStart> POINT =
            new Point<>(FrameStart.class, FrameStart::new, 0, Profiler.Phase.EVENTS.ordinal());

    FrameStart() {}
}
