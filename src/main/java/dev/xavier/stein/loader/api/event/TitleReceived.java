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
 * A title packet (S45: title, subtitle, times, reset) is about to reach the screen. Change it, or
 * cancel to drop it.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class TitleReceived extends CancellableEvent {

    static final Point<TitleReceived> POINT =
            new Point<>(
                    TitleReceived.class,
                    TitleReceived::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    String title;
    String subtitle;
    int fadeIn;
    int stay;
    int fadeOut;

    TitleReceived() {}

    void set(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        this.title = title;
        this.subtitle = subtitle;
        this.fadeIn = fadeIn;
        this.stay = stay;
        this.fadeOut = fadeOut;
    }

    @Override
    void clear() {
        this.title = null;
        this.subtitle = null;
    }

    /** Returns the title (formatted text), or null when the packet sets none. */
    public String title() {
        return title;
    }

    /** Sets the title (formatted text), or null when the packet sets none. */
    public void title(String title) {
        this.title = title;
    }

    /** Returns the subtitle, or null when the packet sets none. */
    public String subtitle() {
        return subtitle;
    }

    /** Sets the subtitle, or null when the packet sets none. */
    public void subtitle(String subtitle) {
        this.subtitle = subtitle;
    }

    /** Returns fade-in ticks (-1: unchanged). */
    public int fadeIn() {
        return fadeIn;
    }

    /** Sets fade-in ticks (-1: unchanged). */
    public void fadeIn(int fadeIn) {
        this.fadeIn = fadeIn;
    }

    /** Returns ticks on screen (-1: unchanged). */
    public int stay() {
        return stay;
    }

    /** Sets ticks on screen (-1: unchanged). */
    public void stay(int stay) {
        this.stay = stay;
    }

    /** Returns fade-out ticks (-1: unchanged). */
    public int fadeOut() {
        return fadeOut;
    }

    /** Sets fade-out ticks (-1: unchanged). */
    public void fadeOut(int fadeOut) {
        this.fadeOut = fadeOut;
    }
}
