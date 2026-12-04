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
 * The game has started (after Minecraft.startGame): window, resources and options are ready. The
 * place to register HUD elements, keys and listeners. Fires once.
 *
 * <p>Replaces {@code SteinMod.afterStartGame}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class GameStarted extends Event {

    static final Point<GameStarted> POINT =
            new Point<>(
                    GameStarted.class,
                    GameStarted::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    GameStarted() {}
}
