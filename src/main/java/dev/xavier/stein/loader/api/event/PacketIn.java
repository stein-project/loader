/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.network.Packet;

/**
 * A play packet from the server, as it arrives, before the game handles it. Cancelled, the game
 * never sees it. Fires on the <b>network thread</b>: do not touch the world, the screens or the
 * renderer here, and answer quickly (every packet passes).
 *
 * <p><b>Contract.</b> Fires before the game acts, on the network thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = Capability.CANCEL,
        chain = Chain.FIRST_WINS,
        thread = EventThread.NETWORK)
public final class PacketIn extends CancellableEvent {

    static final Point<PacketIn> POINT =
            new Point<>(PacketIn.class, PacketIn::new, 0, Profiler.Phase.EVENTS.ordinal());

    Packet<?> packet;

    PacketIn() {}

    void set(Packet<?> packet) {
        this.packet = packet;
    }

    @Override
    void clear() {
        this.packet = null;
    }

    /** Returns the packet. */
    public Packet<?> packet() {
        return packet;
    }
}
