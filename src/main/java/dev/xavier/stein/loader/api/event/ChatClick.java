/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.IChatComponent;

/**
 * A click on a chat text in the chat screen, before the game runs its click event (a link, a
 * command). Cancelled, the game does not.
 *
 * <p>Replaces {@code SteinMod.onChatClick}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class ChatClick extends CancellableEvent {

    static final Point<ChatClick> POINT =
            new Point<>(
                    ChatClick.class, ChatClick::new, Point.OWNED, Profiler.Phase.EVENTS.ordinal());

    GuiScreen screen;
    IChatComponent component;

    ChatClick() {}

    void set(GuiScreen screen, IChatComponent component) {
        this.screen = screen;
        this.component = component;
    }

    @Override
    void clear() {
        this.screen = null;
        this.component = null;
    }

    /** Returns the screen. */
    public GuiScreen screen() {
        return screen;
    }

    /** Returns the part of the text under the mouse. */
    public IChatComponent component() {
        return component;
    }
}
