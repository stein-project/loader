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
 * A client tick (20 per second while the game runs, in menus too). Listen to {@link Start} or
 * {@link End}.
 */
@Experimental(since = "0.2.0")
public final class ClientTick {

    private ClientTick() {}

    /**
     * Before the game's tick (Minecraft.runTick): input, the player and the world have not moved
     * yet.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, chain = Chain.ALL)
    public static final class Start extends Event {

        static final Point<ClientTick.Start> POINT =
                new Point<>(
                        ClientTick.Start.class,
                        ClientTick.Start::new,
                        Point.OWNED,
                        Profiler.Phase.TICK.ordinal());

        Start() {}
    }

    /**
     * After the game's tick: everything of this tick happened. The time spent here counts for the
     * mod in F3.
     *
     * <p>Replaces {@code SteinMod.onTickEnd}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class End extends Event {

        static final Point<ClientTick.End> POINT =
                new Point<>(
                        ClientTick.End.class,
                        ClientTick.End::new,
                        Point.OWNED | Point.TIMED,
                        Profiler.Phase.TICK.ordinal());

        End() {}
    }
}
