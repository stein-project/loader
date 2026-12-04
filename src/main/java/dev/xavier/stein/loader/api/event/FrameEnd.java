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
 * After each frame was shown (the end of Display.update, after the buffer swap), in menus and
 * loading screens too. Runs every frame: answer quickly, without allocating.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class FrameEnd extends Event {

    static final Point<FrameEnd> POINT =
            new Point<>(FrameEnd.class, FrameEnd::new, 0, Profiler.Phase.EVENTS.ordinal());

    FrameEnd() {}
}
