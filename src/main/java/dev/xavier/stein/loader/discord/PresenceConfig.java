/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The Discord page's settings, kept in the Loader's own file (config/steinloader.json, object
 * {@code "discord"}). On by default; the player can turn it off on the Discord page of the Loader
 * menu, and that choice is kept.
 */
public final class PresenceConfig {

    /** The one instance, read with the Loader's configuration. */
    static final PresenceConfig INSTANCE = new PresenceConfig();

    /** The activity shows on the player's Discord profile. */
    boolean enabled = true;

    /**
     * The player switched it themselves. The Loader writes its whole file, so players of the
     * version where it came off by default have {@code "enabled": false} saved without ever
     * choosing it: only a choice of their own keeps it off.
     */
    boolean chosen = false;

    /** The server's address ("Playing on mc.example.net"); off, just "Multiplayer". */
    boolean showServer = true;

    /** The time since joining the world or the server. */
    boolean showTime = true;

    /** Also in the menus and in singleplayer; off, only on servers. */
    boolean showMenu = true;

    /** A button to the project's Discord server. */
    boolean button = true;

    /** A second button, to the project's site. */
    boolean siteButton = true;

    PresenceConfig() {}

    /** Reads the {@code "discord"} object of config/steinloader.json (null: the defaults). */
    public static void read(JsonObject o) {
        if (o == null) {
            return;
        }
        PresenceConfig c = INSTANCE;
        c.chosen = bool(o, "chosen", c.chosen);
        if (c.chosen) {
            c.enabled = bool(o, "enabled", c.enabled);
        }
        c.showServer = bool(o, "showServer", c.showServer);
        c.showTime = bool(o, "showTime", c.showTime);
        c.showMenu = bool(o, "showMenu", c.showMenu);
        c.button = bool(o, "button", c.button);
        c.siteButton = bool(o, "siteButton", c.siteButton);
    }

    /** The settings as the {@code "discord"} object of config/steinloader.json. */
    public static JsonObject write() {
        PresenceConfig c = INSTANCE;
        JsonObject o = new JsonObject();
        o.addProperty("enabled", c.enabled);
        o.addProperty("chosen", c.chosen);
        o.addProperty("showServer", c.showServer);
        o.addProperty("showTime", c.showTime);
        o.addProperty("showMenu", c.showMenu);
        o.addProperty("button", c.button);
        o.addProperty("siteButton", c.siteButton);
        return o;
    }

    private static boolean bool(JsonObject o, String name, boolean fallback) {
        JsonElement e = o.get(name);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : fallback;
        } catch (RuntimeException bad) {
            return fallback;
        }
    }
}
