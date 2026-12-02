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
 * A connection to a server is starting (the connecting screen opened).
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, chain = Chain.ALL)
public final class ServerConnecting extends Event {

    static final Point<ServerConnecting> POINT =
            new Point<>(
                    ServerConnecting.class,
                    ServerConnecting::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    String address;

    ServerConnecting() {}

    void set(String address) {
        this.address = address;
    }

    @Override
    void clear() {
        this.address = null;
    }

    /** Returns the server's address, as typed (host or host:port). */
    public String address() {
        return address;
    }
}
