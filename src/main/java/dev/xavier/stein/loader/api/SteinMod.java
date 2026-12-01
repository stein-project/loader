/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

/**
 * A Stein Loader mod: the entry point the Loader creates once and owns.
 *
 * <p>Registration is through ServiceLoader: the mod jar carries
 * META-INF/services/dev.xavier.stein.loader.api.SteinMod with the class name, which needs a public
 * no-argument constructor. The constructor is where a mod registers its listeners ({@link
 * dev.xavier.stein.loader.api.event.Events#on}), drawing descriptions, HUD elements and keys:
 * everything it registers there belongs to the mod.
 *
 * <p>The methods here are services, not events: the mod's options on the Panel, its settings
 * screen, and being turned off and back on by a server. All of them run on the game thread. An
 * error in one mod is logged and the game (and the other mods) carry on.
 */
public interface SteinMod {

    /**
     * The mod's settings screen, opened by the Configure button of the Stein Loader menu.
     *
     * @param parent the screen to return to on close (GuiScreen)
     * @return the screen (GuiScreen), or null if the mod has none; if not overridden, the button is
     *     disabled
     */
    default Object configScreen(Object parent) {
        return null;
    }

    /**
     * What the mod offers the player during a match: its options and screens on the Panel page
     * (right Shift). Called every time the Panel opens — describe, do not store: the values are
     * read on the spot. If not overridden, the mod does not appear in the Panel list.
     *
     * @param page the mod's page, empty, to fill in
     */
    default void onPage(Page page) {}

    /**
     * The current server turned this whole mod off. Its events stop, and its HUD elements, Panel
     * page and keys leave the game, with nothing the player chose changed: this is for what the
     * Loader does not see (threads of the mod, something set on the game). Nothing else arrives
     * until {@link #onResume}.
     */
    @Experimental(since = "0.1.31")
    default void onSuspend() {}

    /** The mod is back: the player left that server, or the server gave it back. */
    @Experimental(since = "0.1.31")
    default void onResume() {}
}
