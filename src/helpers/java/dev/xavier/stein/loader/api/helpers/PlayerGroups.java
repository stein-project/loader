/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Log;
import dev.xavier.stein.loader.api.Players;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Players' groups (clan, team, guild — whatever name the server uses) as most servers show them,
 * and the shape of a nick.
 *
 * <p>Built only on the public API ({@link Players}: the team prefix and the Tab name). Call from
 * the game thread.
 */
@Experimental(since = "0.2.0")
public final class PlayerGroups {

    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern COLOR_CODE = Pattern.compile("§.");
    private static final Map<String, Function<String, String>> RESOLVERS = new LinkedHashMap<>();
    private static final Map<String, String> GROUPS = new HashMap<>();
    private static long groupsAt;

    private PlayerGroups() {}

    /**
     * The player's group (clan, team, guild — whatever name the server uses), or null. Whoever
     * knows the server's convention registers a {@link #groupResolver}; with none that answers, the
     * most common way applies: what is between brackets in the team prefix ("§b[ABC] " -> "ABC")
     * or, failing that, in the name the server sends to the Tab ("[ABC] Nick"). Cached for one
     * second: it can be asked per player on every frame without sweeping the Tab.
     */
    public static String group(String nick) {
        if (nick == null) {
            return null;
        }
        long now = System.nanoTime();
        if (now - groupsAt > Relations.CACHE_NANOS) {
            GROUPS.clear();
            groupsAt = now;
        }
        if (GROUPS.containsKey(nick)) {
            return GROUPS.get(nick);
        }
        String tag = null;
        for (Function<String, String> r : RESOLVERS.values()) {
            try {
                tag = r.apply(nick);
            } catch (RuntimeException e) {
                Log.of("players").error("group resolver failed", e);
            }
            if (tag != null) {
                break;
            }
        }
        if (tag != null && tag.isEmpty()) {
            tag = null; // whoever knows the server decided: no group
        } else if (tag == null) {
            tag = bracketTag(Players.prefix(nick));
        }
        if (tag == null) {
            tag = bracketTag(Players.tabName(nick));
        }
        GROUPS.put(nick, tag);
        return tag;
    }

    /**
     * Registers (or, with null, removes) whoever works out a player's group on this server — a mod
     * that knows its convention (a team with a special name, a tag rule). Returns the group; "" for
     * "no group" (decided: the common way is not even tried); null to leave it to the others — in
     * registration order, the first that answers wins, and only with none does the common way apply
     * ({@link #group}).
     */
    public static void groupResolver(String source, Function<String, String> resolver) {
        if (resolver == null) {
            RESOLVERS.remove(source);
        } else {
            RESOLVERS.put(source, resolver);
        }
        GROUPS.clear();
        Relations.changed();
    }

    /**
     * The bracketed tag of a text, without colors and spaces ("§b[ ABC ] Nick" -> "ABC"), or null.
     */
    public static String bracketTag(String text) {
        if (text == null) {
            return null;
        }
        String clean = COLOR_CODE.matcher(text).replaceAll("").trim();
        int open = clean.indexOf('[');
        int close = clean.indexOf(']', open + 1);
        if (open < 0 || close <= open + 1) {
            return null;
        }
        String t = clean.substring(open + 1, close).trim();
        return t.isEmpty() ? null : t;
    }

    /** A possible Minecraft nick (letters, digits and _, 1 to 16)? */
    public static boolean isValidNick(String s) {
        return s != null && NICK.matcher(s).matches();
    }
}
