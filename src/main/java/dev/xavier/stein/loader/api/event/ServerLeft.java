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
 * The connection ended: the disconnect screen opened (with the reason), or the player left to the
 * menus. Fires once per connection.
 *
 * <p>Replaces {@code SteinMod.onDisconnected} (which only saw the disconnect screen).
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class ServerLeft extends Event {

    static final Point<ServerLeft> POINT =
            new Point<>(
                    ServerLeft.class,
                    ServerLeft::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    String address;
    String reason;

    ServerLeft() {}

    void set(String address, String reason) {
        this.address = address;
        this.reason = reason;
    }

    @Override
    void clear() {
        this.address = null;
        this.reason = null;
    }

    /** Returns the server's address, or "". */
    public String address() {
        return address;
    }

    /** Returns the disconnect screen's reason, or null when the player left. */
    public String reason() {
        return reason;
    }
}
