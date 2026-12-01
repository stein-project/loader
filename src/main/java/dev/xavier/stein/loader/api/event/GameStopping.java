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
 * The game is exiting: save what must survive. Fires once, on the Loader's shutdown thread, while
 * the game is going away: do not touch the world, the screens or the renderer.
 *
 * <p>Replaces {@code SteinMod.onShutdown}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the Loader's shutdown thread;
 * every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, chain = Chain.ALL, thread = EventThread.SHUTDOWN)
public final class GameStopping extends Event {

    static final Point<GameStopping> POINT =
            new Point<>(GameStopping.class, GameStopping::new, 0, Profiler.Phase.EVENTS.ordinal());

    GameStopping() {}
}
