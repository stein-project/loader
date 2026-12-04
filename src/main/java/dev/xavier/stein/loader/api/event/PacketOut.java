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
 * A play packet the client is about to send (NetHandlerPlayClient.addToSendQueue), on the game
 * thread. Hand another packet, or cancel to send nothing. Sending is logic: the server sees the
 * result.
 *
 * <p>Not every packet passes here: the ones the network thread sends itself (the answer to the
 * server's keep-alive) and the ones the game hands straight to the connection (the client brand
 * right after joining, the resource pack status) go out without it.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.REPLACE, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class PacketOut extends CancellableEvent {

    static final Point<PacketOut> POINT =
            new Point<>(
                    PacketOut.class, PacketOut::new, Point.OWNED, Profiler.Phase.EVENTS.ordinal());

    Packet<?> packet;

    PacketOut() {}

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

    /** Sets the packet. */
    public void packet(Packet<?> packet) {
        this.packet = packet;
    }
}
