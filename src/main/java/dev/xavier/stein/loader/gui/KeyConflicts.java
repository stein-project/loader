/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */
package dev.xavier.stein.loader.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;

/**
 * Keys that more than one of the game's key bindings use: the Panel marks them the way the game's
 * Controls screen marks them in red, so a mod's key that also sprints or drops an item shows up
 * before the player finds out in a fight.
 */
final class KeyConflicts {

    private KeyConflicts() {}

    /** True when two or more bindings (the game's and every mod's) use this code. */
    static boolean taken(int code) {
        if (code == 0) {
            return false;
        }
        int n = 0;
        for (KeyBinding b : bindings()) {
            if (b.getKeyCode() == code && ++n > 1) {
                return true;
            }
        }
        return false;
    }

    /**
     * The names of every binding that uses {@code code}, as the Controls screen writes them, or
     * null when fewer than two do. Only for the hint under the mouse, not every frame.
     */
    static String names(int code) {
        if (!taken(code)) {
            return null;
        }
        StringBuilder s = new StringBuilder();
        for (KeyBinding b : bindings()) {
            if (b.getKeyCode() == code) {
                if (s.length() > 0) {
                    s.append(", ");
                }
                s.append(I18n.format(b.getKeyDescription()));
            }
        }
        return s.toString();
    }

    private static KeyBinding[] bindings() {
        return Minecraft.getMinecraft().gameSettings.keyBindings;
    }
}
