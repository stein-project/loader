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
 * A plugin message (custom payload) between the server and the client. Listen to {@link In} or
 * {@link Out}.
 */
@Experimental(since = "0.2.0")
public final class PluginMessage {

    private PluginMessage() {}

    /**
     * A plugin message from the server (S3F), on the game thread; the game handles it as usual.
     *
     * <p>Replaces {@code SteinMod.onCustomPayload}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class In extends Event {

        static final Point<PluginMessage.In> POINT =
                new Point<>(
                        PluginMessage.In.class,
                        PluginMessage.In::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

        String channel;
        byte[] data;

        In() {}

        void set(String channel, byte[] data) {
            this.channel = channel;
            this.data = data;
        }

        @Override
        void clear() {
            this.channel = null;
            this.data = null;
        }

        /** Returns the channel. */
        public String channel() {
            return channel;
        }

        /** Returns a copy of the payload's bytes. */
        public byte[] data() {
            return data;
        }
    }

    /**
     * A plugin message the client is about to send (C17) through
     * NetHandlerPlayClient.addToSendQueue, on the game thread. Cancelled, it is not sent. Messages
     * the game hands straight to the connection (the client brand right after joining) and the rare
     * ones sent from the network thread go out without it.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Out extends CancellableEvent {

        static final Point<PluginMessage.Out> POINT =
                new Point<>(
                        PluginMessage.Out.class,
                        PluginMessage.Out::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

        String channel;
        byte[] data;

        Out() {}

        void set(String channel, byte[] data) {
            this.channel = channel;
            this.data = data;
        }

        @Override
        void clear() {
            this.channel = null;
            this.data = null;
        }

        /** Returns the channel. */
        public String channel() {
            return channel;
        }

        /** Returns a copy of the payload's bytes. */
        public byte[] data() {
            return data;
        }
    }
}
