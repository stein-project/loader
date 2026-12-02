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
 * The lines of the F3 screen were built, every frame while it shows: {@link Side#LEFT} (the game's
 * position and world lines) and {@link Side#RIGHT} (system lines, with the Stein lines already in).
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; each listener gets the value
 * the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class DebugText extends Event {

    static final Point<DebugText> POINT =
            new Point<>(DebugText.class, DebugText::new, 0, Profiler.Phase.EVENTS.ordinal());

    DebugText.Side side;
    List<String> lines;

    DebugText() {}

    void set(DebugText.Side side, List<String> lines) {
        this.side = side;
        this.lines = lines;
    }

    @Override
    void clear() {
        this.side = null;
        this.lines = null;
    }

    /** Returns which side of the F3 screen. */
    public DebugText.Side side() {
        return side;
    }

    /** Returns the lines: add, remove or change them. */
    public List<String> lines() {
        return lines;
    }

    /** A side of the F3 screen. */
    public enum Side {
        /** The left column: position, world and chunk lines. */
        LEFT,
        /** The right column: Java, memory, the graphics card, the targeted block. */
        RIGHT
    }
}
