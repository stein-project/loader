/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Screens;

import java.util.List;

/**
 * Small conveniences over {@link Screens}.
 *
 * <p>Built only on the public API. Game thread.
 */
@Experimental(since = "0.2.0")
public final class ScreenHelpers {

    private ScreenHelpers() {}

    /**
     * The button in this list with that id, or null.
     *
     * @param buttons a screen's buttons (GuiButton)
     * @param id the button id
     * @return the button, or null
     */
    public static Object findButton(List<Object> buttons, int id) {
        for (Object b : buttons) {
            if (Screens.buttonId(b) == id) {
                return b;
            }
        }
        return null;
    }
}
