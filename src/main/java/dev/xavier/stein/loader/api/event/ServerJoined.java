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
 * Joining a server or a singleplayer world completed (the join packet was handled).
 *
 * <p>Replaces {@code SteinMod.onJoinGame}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class ServerJoined extends Event {

    static final Point<ServerJoined> POINT =
            new Point<>(
                    ServerJoined.class,
                    ServerJoined::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    String address;

    ServerJoined() {}

    void set(String address) {
        this.address = address;
    }

    @Override
    void clear() {
        this.address = null;
    }

    /** Returns the server's address, or "" for a singleplayer world. */
    public String address() {
        return address;
    }
}
