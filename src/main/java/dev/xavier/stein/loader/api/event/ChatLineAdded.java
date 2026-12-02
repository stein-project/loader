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
 * Any message about to enter the chat (from the server, the game or a mod), after {@link
 * ChatReceived}. Change it, or cancel to keep it out.
 *
 * <p>Replaces {@code SteinMod.onChatLine}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class ChatLineAdded extends CancellableEvent {

    static final Point<ChatLineAdded> POINT =
            new Point<>(
                    ChatLineAdded.class,
                    ChatLineAdded::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    IChatComponent message;
    int id;

    ChatLineAdded() {}

    void set(IChatComponent message, int id) {
        this.message = message;
        this.id = id;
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

    /** Returns the game's line id (0, or the id of a line replaced in place). */
    public int id() {
        return id;
    }
}
