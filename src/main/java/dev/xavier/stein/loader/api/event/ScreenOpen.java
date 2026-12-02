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

/**
 * A screen is about to open, or the current one to close (every Minecraft.displayGuiScreen: the
 * game's, the mods'). Hand another screen (or null) to open that instead, or cancel to keep the
 * current one. A null screen with no world becomes the title screen, as the game does.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.REPLACE, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class ScreenOpen extends CancellableEvent {

    static final Point<ScreenOpen> POINT =
            new Point<>(
                    ScreenOpen.class,
                    ScreenOpen::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    GuiScreen current;
    GuiScreen screen;

    ScreenOpen() {}

    void set(GuiScreen current, GuiScreen screen) {
        this.current = current;
        this.screen = screen;
    }

    @Override
    void clear() {
        this.current = null;
        this.screen = null;
    }

    /** Returns the screen open now, or null (playing). */
    public GuiScreen current() {
        return current;
    }

    /** Returns the screen about to open, or null (closing the current one). */
    public GuiScreen screen() {
        return screen;
    }

    /** Sets the screen about to open, or null (closing the current one). */
    public void screen(GuiScreen screen) {
        this.screen = screen;
    }
}
