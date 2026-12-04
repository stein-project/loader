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
 * What the player sends from the chat screen (a message or a command), before it goes out. Change
 * it, or cancel to send nothing.
 *
 * <p>Replaces {@code SteinMod.onSendChat}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class ChatSend extends CancellableEvent {

    static final Point<ChatSend> POINT =
            new Point<>(
                    ChatSend.class, ChatSend::new, Point.OWNED, Profiler.Phase.EVENTS.ordinal());

    String message;

    ChatSend() {}

    void set(String message) {
        this.message = message;
    }

    @Override
    void clear() {
        this.message = null;
    }

    /** Returns the text (a chat line or a command). */
    public String message() {
        return message;
    }

    /** Sets the text (a chat line or a command). */
    public void message(String message) {
        this.message = message;
    }
}
