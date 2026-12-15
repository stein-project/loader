/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.Loader;
import dev.xavier.stein.loader.Remote;
import dev.xavier.stein.loader.api.Lang;
import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Stein's Discord Rich Presence: the player's Discord profile shows that they play Stein, where
 * (menu, singleplayer, the server's address) and for how long, with a button to the project's
 * Discord. On by default; the player turns it off on the Discord page of the Loader menu.
 *
 * <p>The game's thread only works out what to show, once per change, and hands it over; a thread of
 * its own talks to the Discord app ({@link DiscordIpc}), so a missing or slow Discord never holds a
 * frame. Without Discord it tries again every {@link #RETRY_MS}.
 */
public final class RichPresence {

    /**
     * Stein's application on Discord (its name is what follows "Playing"); {@code
     * -Dsteinloader.discordAppId=...} uses another one, for tests.
     */
    private static final String APPLICATION_ID =
            System.getProperty("steinloader.discordAppId", "1582178373831229553");

    /** The application's large image, by the name it has among its Rich Presence assets. */
    private static final String IMAGE = "stein";

    private static final String GAME = "Minecraft 1.8.9";

    /** The project's site, for the second button. */
    private static final String SITE = "https://stein-project.github.io";

    private static final long POLL_MS = 1_000L;
    private static final long RETRY_MS = 15_000L;

    private static final int MENU = 0;
    private static final int SINGLEPLAYER = 1;
    private static final int MULTIPLAYER = 2;

    // The game thread's view: what was last worked out, to notice a change.
    private static int kind = -1;
    private static String address;
    private static String typedAddress;
    private static long since;
    private static int settings = -1;
    private static String language;
    private static String invite;

    // Handed to the presence thread: the activity (null clears it) and its version.
    private static volatile boolean wanted;
    private static volatile JsonObject activity;
    private static volatile int version;

    private static Thread thread;

    private RichPresence() {}

    /** Every tick, from the Loader: what to show, when it changed. */
    public static void tick() {
        PresenceConfig c = PresenceConfig.INSTANCE;
        if (!c.enabled) {
            wanted = false;
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        int k;
        String typed = null;
        if (mc.theWorld == null) {
            k = MENU;
        } else if (mc.isSingleplayer()) {
            k = SINGLEPLAYER;
        } else {
            k = MULTIPLAYER;
            ServerData data = mc.getCurrentServerData();
            typed = data == null ? null : data.serverIP;
        }
        String lang = mc.gameSettings.language;
        String link = Remote.discord();
        int s = settings(c);
        if (k != kind || !Objects.equals(typed, typedAddress)) {
            since = System.currentTimeMillis() / 1000L;
            kind = k;
            typedAddress = typed;
            address = clean(typed);
            publish(c);
        } else if (s != settings || !Objects.equals(lang, language) || !link.equals(invite)) {
            publish(c);
        }
        settings = s;
        language = lang;
        invite = link;
        wanted = true;
        if (thread == null) {
            thread = new Thread(RichPresence::run, "stein-discord");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /** The Discord page, opened from the Loader menu. */
    public static Page page() {
        PresenceConfig c = PresenceConfig.INSTANCE;
        Page page = new Page(Lang.tr("steinloader.discord.title"));
        page.section(Lang.tr("steinloader.discord.section"));
        page.option(
                Option.toggle(
                                Lang.tr("steinloader.discord.enabled"),
                                () -> c.enabled,
                                v -> {
                                    c.enabled = v;
                                    c.chosen = true;
                                    save();
                                })
                        .describe(Lang.tr("steinloader.discord.enabled.hint")));
        page.option(
                toggle("showServer", () -> c.showServer, v -> c.showServer = v)
                        .visibleWhen(() -> c.enabled));
        page.option(
                toggle("showTime", () -> c.showTime, v -> c.showTime = v)
                        .visibleWhen(() -> c.enabled));
        page.option(
                toggle("showMenu", () -> c.showMenu, v -> c.showMenu = v)
                        .visibleWhen(() -> c.enabled));
        page.option(
                toggle("button", () -> c.button, v -> c.button = v).visibleWhen(() -> c.enabled));
        page.option(
                toggle("siteButton", () -> c.siteButton, v -> c.siteButton = v)
                        .visibleWhen(() -> c.enabled));
        page.restore(
                () -> {
                    PresenceConfig d = new PresenceConfig();
                    c.enabled = d.enabled;
                    c.chosen = d.chosen;
                    c.showServer = d.showServer;
                    c.showTime = d.showTime;
                    c.showMenu = d.showMenu;
                    c.button = d.button;
                    c.siteButton = d.siteButton;
                    save();
                });
        return page;
    }

    private static Option toggle(String key, BooleanSupplier get, Consumer<Boolean> set) {
        return Option.toggle(
                        Lang.tr("steinloader.discord." + key),
                        get,
                        v -> {
                            set.accept(v);
                            save();
                        })
                .describe(Lang.tr("steinloader.discord." + key + ".hint"));
    }

    private static void save() {
        Loader l = Loader.get();
        if (l != null) {
            l.saveConfig();
        }
    }

    /** The choices that change the activity, as one number. */
    private static int settings(PresenceConfig c) {
        return (c.showServer ? 1 : 0)
                | (c.showTime ? 2 : 0)
                | (c.showMenu ? 4 : 0)
                | (c.button ? 8 : 0)
                | (c.siteButton ? 16 : 0);
    }

    /** Works out the activity and hands it to the presence thread. */
    private static void publish(PresenceConfig c) {
        JsonObject a = null;
        if (kind == MULTIPLAYER || c.showMenu) {
            a = new JsonObject();
            a.addProperty("details", details(c));
            a.addProperty("state", GAME);
            if (c.showTime) {
                JsonObject t = new JsonObject();
                t.addProperty("start", since);
                a.add("timestamps", t);
            }
            JsonObject assets = new JsonObject();
            assets.addProperty("large_image", IMAGE);
            assets.addProperty("large_text", "Stein");
            a.add("assets", assets);
            // Discord takes at most two buttons: the project's Discord, then its site.
            JsonArray buttons = new JsonArray();
            String url = Remote.discord();
            if (c.button && !url.isEmpty()) {
                buttons.add(button(Lang.tr("steinloader.discord.join"), url));
            }
            if (c.siteButton) {
                buttons.add(button(Lang.tr("steinloader.discord.site"), SITE));
            }
            if (buttons.size() > 0) {
                a.add("buttons", buttons);
            }
        }
        activity = a;
        version++;
    }

    private static JsonObject button(String label, String url) {
        JsonObject b = new JsonObject();
        b.addProperty("label", label);
        b.addProperty("url", url);
        return b;
    }

    private static String details(PresenceConfig c) {
        return switch (kind) {
            case MENU -> Lang.tr("steinloader.discord.inMenu");
            case SINGLEPLAYER -> Lang.tr("steinloader.discord.inSingleplayer");
            default ->
                    c.showServer && address != null && !address.isEmpty()
                            ? Lang.tr("steinloader.discord.onServer", address)
                            : Lang.tr("steinloader.discord.inMultiplayer");
        };
    }

    /** The address as typed, in lower case and without the default port. */
    private static String clean(String ip) {
        if (ip == null) {
            return null;
        }
        String s = ip.trim().toLowerCase(Locale.ROOT);
        return s.endsWith(":25565") ? s.substring(0, s.length() - 6) : s;
    }

    /** The presence thread: connects, sends each new activity, and lets go when turned off. */
    private static void run() {
        long pid = ProcessHandle.current().pid();
        DiscordIpc ipc = null;
        int sent = -1;
        long retryAt = 0L;
        String lastProblem = null;
        while (true) {
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                return;
            }
            if (!wanted) {
                if (ipc != null) {
                    ipc.close(); // Discord clears the activity with the connection
                    ipc = null;
                    Log.info("loader", "Discord: presence off");
                }
                continue;
            }
            long now = System.currentTimeMillis();
            if (ipc == null) {
                if (now < retryAt) {
                    continue;
                }
                try {
                    ipc = DiscordIpc.connect(APPLICATION_ID);
                    sent = -1;
                    lastProblem = null;
                    Log.info("loader", "Discord: connected");
                } catch (IOException | RuntimeException e) {
                    retryAt = now + RETRY_MS;
                    lastProblem = report(e, lastProblem);
                    continue;
                }
            }
            int v = version;
            if (v == sent) {
                continue;
            }
            try {
                ipc.setActivity(activity, pid);
                sent = v;
            } catch (IOException | RuntimeException e) {
                ipc.close();
                ipc = null;
                retryAt = now + RETRY_MS;
                lastProblem = report(e, lastProblem);
            }
        }
    }

    /** Logs a problem once, not every retry: Discord closed is the usual case. */
    private static String report(Exception e, String last) {
        String m = String.valueOf(e.getMessage());
        if (!m.equals(last)) {
            Log.info("loader", "Discord: not shown (" + m + "); trying again every 15 s");
        }
        return m;
    }
}
