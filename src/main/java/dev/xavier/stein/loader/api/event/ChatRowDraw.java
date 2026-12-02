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
 * A chat row was just drawn, in the chat's own coordinates (already moved and scaled). Every row on
 * screen, every frame: answer quickly, without allocating.
 *
 * <p>Replaces {@code SteinMod.onChatRowDrawn}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
public final class ChatRowDraw extends Event {

    static final Point<ChatRowDraw> POINT =
            new Point<>(ChatRowDraw.class, ChatRowDraw::new, 0, Profiler.Phase.HOOKS.ordinal());

    IChatComponent message;
    int x;
    int y;
    int width;
    int alpha;

    ChatRowDraw() {}

    void set(IChatComponent message, int x, int y, int width, int alpha) {
        this.message = message;
        this.x = x;
        this.y = y;
        this.width = width;
        this.alpha = alpha;
    }

    @Override
    void clear() {
        this.message = null;
    }

    /** Returns the message the row belongs to. */
    public IChatComponent message() {
        return message;
    }

    /** Returns where the row's text starts, in the chat's own coordinates. */
    public int x() {
        return x;
    }

    /** Returns the row's top. */
    public int y() {
        return y;
    }

    /** Returns the row's dark box width. */
    public int width() {
        return width;
    }

    /** Returns how visible the row is (0 to 255). */
    public int alpha() {
        return alpha;
    }
}
