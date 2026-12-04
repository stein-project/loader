/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Mods;

/**
 * Which mod asked a helper for something, and whether that mod still runs: the helpers' listeners
 * are shared by every mod and never stop as a whole, so each one drops what a turned-off mod asked
 * of it (a switch, a queued click, a callback) and keeps serving the others.
 */
final class Callers {

    private Callers() {}

    /** The mod calling the helper now ({@link Mods#caller}), or null for none. */
    static String caller() {
        return Mods.caller();
    }

    /**
     * Whether what this mod asked still applies: no mod (null), or a mod that is running.
     *
     * <p>Null is the code of no mod (the Loader, the Bridge, the helpers themselves), which is
     * never turned off. {@link Mods#caller} finds a mod from any class of its package on the stack,
     * or else, on the game thread only, from the mod whose callback or listener the Loader is
     * running. A mod calling from outside its package on any other thread (the network thread's
     * {@code PacketIn} listeners, a thread of its own) stays unidentified (null).
     */
    static boolean active(String mod) {
        return mod == null || Mods.isActive(mod);
    }
}
