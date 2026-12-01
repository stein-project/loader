/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Screens;

import net.minecraft.client.gui.GuiButton;

import java.util.List;

/**
 * Small conveniences over {@link Screens} and the game's buttons.
 *
 * <p>Built only on the public API. Game thread.
 */
@Experimental(since = "0.2.0")
public final class ScreenHelpers {

    private ScreenHelpers() {}

    /**
     * The button in this list with that id, or null.
     *
     * @param buttons a screen's buttons, such as {@link
     *     dev.xavier.stein.loader.api.event.ScreenInit.Post#buttons()}
     * @param id the button id
     * @return the button, or null
     */
    public static GuiButton findButton(List<? extends GuiButton> buttons, int id) {
        for (GuiButton b : buttons) {
            if (b != null && b.id == id) {
                return b;
            }
        }
        return null;
    }
}
