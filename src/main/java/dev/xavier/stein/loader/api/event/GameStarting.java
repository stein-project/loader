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
 * The game is about to start (before Minecraft.startGame): the mods are loaded, nothing of the game
 * is. The place to add resource packs and read configuration that the first resource load needs.
 * Fires once.
 *
 * <p>Replaces {@code SteinMod.beforeStartGame}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, chain = Chain.ALL)
public final class GameStarting extends Event {

    static final Point<GameStarting> POINT =
            new Point<>(
                    GameStarting.class,
                    GameStarting::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    GameStarting() {}
}
