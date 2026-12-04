/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

import dev.xavier.stein.loader.api.spi.Host;

/**
 * The other mods: which are loaded, and in what version.
 *
 * <p>To use another mod, declare it in steinmod.json — {@code "depends": {"id": "version"}} if
 * yours does not work without it, {@code "optional"} if it does. The Loader only starts yours with
 * what it asks for enabled, and in the requested version, and starts the requested one first. The
 * mods share the same class loader: with the other one compiled in (on your build's classpath),
 * yours calls its classes directly. With {@code optional}, check {@link #isLoaded} before touching
 * any of its classes — the class is only looked up when the code that uses it runs.
 */
public final class Mods {

    private Mods() {}

    /** The mod with this id (the "id" in steinmod.json) has started and is running. */
    public static boolean isLoaded(String id) {
        return Host.INSTANCE.modLoaded(id);
    }

    /** The version of the loaded mod with this id, or null if it is not loaded. */
    public static String version(String id) {
        return Host.INSTANCE.modVersion(id);
    }

    /**
     * The id of the mod calling into your code: the first class on the call stack that belongs to a
     * loaded mod (by the package of its entry class), or else, on the game thread, the mod whose
     * callback or listener the Loader is running; null when no mod is calling (the game, the
     * Loader) or none can be told (off the game thread, from a class outside every mod's package).
     *
     * <p>For shared code that keeps something per mod — a library several mods call, the API's own
     * helpers — so it can drop what a mod asked for while that mod is turned off ({@link
     * #isActive}). It walks the stack: call it when a mod asks for something, not every frame.
     *
     * @return the calling mod's id, or null
     */
    @Experimental(since = "0.2.0")
    public static String caller() {
        return Host.INSTANCE.modCaller();
    }

    /**
     * Whether the mod is loaded and running now: not turned off by the player, by the server, or
     * because one of its mixin handlers failed. While it is off its listeners, drawing and HUD
     * elements stop; shared code checks this to ignore what that mod asked of it. No allocation:
     * fine to call every tick.
     *
     * @param id the mod's id (null: false)
     * @return true while the mod runs
     */
    @Experimental(since = "0.2.0")
    public static boolean isActive(String id) {
        return Host.INSTANCE.modActive(id);
    }
}
