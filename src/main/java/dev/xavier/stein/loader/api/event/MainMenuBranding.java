/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import java.util.List;

/**
 * The version lines in the title screen's bottom-left corner ("Minecraft 1.8.9", the Stein lines),
 * every frame of the title screen.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; each listener gets the value
 * the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class MainMenuBranding extends Event {

    static final Point<MainMenuBranding> POINT =
            new Point<>(
                    MainMenuBranding.class,
                    MainMenuBranding::new,
                    0,
                    Profiler.Phase.EVENTS.ordinal());

    List<String> lines;

    MainMenuBranding() {}

    void set(List<String> lines) {
        this.lines = lines;
    }

    @Override
    void clear() {
        this.lines = null;
    }

    /** Returns the lines, from top to bottom: add or change them. */
    public List<String> lines() {
        return lines;
    }
}
