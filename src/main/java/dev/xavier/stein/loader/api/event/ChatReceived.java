/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.util.IChatComponent;

/**
 * A chat packet's message, before it reaches the chat (types 0 and 1) or the action bar (type 2).
 * Change it, or cancel to drop it.
 *
 * <p>Replaces {@code SteinMod.onChat} (which saw types 0 and 1 only).
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class ChatReceived extends CancellableEvent {

    static final Point<ChatReceived> POINT =
            new Point<>(
                    ChatReceived.class,
                    ChatReceived::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    IChatComponent message;
    int type;

    ChatReceived() {}

    void set(IChatComponent message, int type) {
        this.message = message;
        this.type = type;
    }

    @Override
    void clear() {
        this.message = null;
    }

    /** Returns the message. */
    public IChatComponent message() {
        return message;
    }

    /** Sets the message. */
    public void message(IChatComponent message) {
        this.message = message;
    }

    /** Returns the packet's type: 0 chat, 1 system, 2 action bar. */
    public int type() {
        return type;
    }
}
