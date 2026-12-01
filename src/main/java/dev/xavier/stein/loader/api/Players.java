/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

import dev.xavier.stein.loader.api.spi.Host;

import java.util.List;

/**
 * The server's players as the client knows them: the Tab list and each one's scoreboard team (the
 * group a server shows in brackets: {@code helpers.PlayerGroups}).
 *
 * <p>Applies to whoever is online in the Tab, near or far; whoever is not in the Tab (NPC, player
 * hidden by the server) answers null/empty. Call from the game thread.
 */
@Experimental(since = "0.1.16")
public final class Players {

    private Players() {}

    /** Your nick, or null outside a world. */
    public static String self() {
        return Host.INSTANCE.selfName();
    }

    /** The nicks in the Tab list. */
    public static List<String> online() {
        return Host.INSTANCE.onlinePlayers();
    }

    /** The name of the player's scoreboard team, or null. */
    public static String team(String nick) {
        return Host.INSTANCE.playerTeam(nick);
    }

    /** The team prefix (with the color codes), or "". */
    public static String prefix(String nick) {
        return Host.INSTANCE.playerPrefix(nick);
    }

    /** The team suffix (with the color codes), or "". */
    public static String suffix(String nick) {
        return Host.INSTANCE.playerSuffix(nick);
    }

    /**
     * The name as the Tab shows it (the server's, or prefix + nick + suffix), with the color codes;
     * null if not present.
     */
    public static String tabName(String nick) {
        return Host.INSTANCE.playerTabName(nick);
    }

    /**
     * Only the name the <b>server</b> sends to the Tab (with the color codes), or null when it
     * sends none and the Tab builds the name from the team. That is where many servers put the
     * clan: "[ABC] Nick".
     */
    public static String displayName(String nick) {
        return Host.INSTANCE.playerDisplayName(nick);
    }

    /**
     * The nick of a Tab row (the NetworkPlayerInfo that onPlayerListName and onPlayerList receive),
     * or null.
     */
    public static String nickOf(Object playerInfo) {
        return Host.INSTANCE.playerInfoNick(playerInfo);
    }

    /** The player's ping in the Tab, in ms, or -1. */
    public static int ping(String nick) {
        return Host.INSTANCE.playerPing(nick);
    }

    /** A row of the Tab list, read in one go ({@link #list}). */
    public static final class Entry {
        /** The player's nick. */
        public final String nick;

        /**
         * As the Tab shows it (the server's name, or the team's prefix + nick + suffix), with
         * colors.
         */
        public final String tabName;

        /** The scoreboard team's name, or "". */
        public final String team;

        /** Ms; 0 while the server has not measured. */
        public final int ping;

        /** In spectator mode. */
        public final boolean spectator;

        /**
         * The server sent a skin (otherwise the game shows the default: server without
         * authentication).
         */
        public final boolean hasSkin;

        /**
         * A row of the Tab list.
         *
         * @param nick the nick
         * @param tabName the name as the Tab shows it, with colors
         * @param team the scoreboard team name, or ""
         * @param ping the ping in ms (0 = not measured yet)
         * @param spectator in spectator mode
         * @param hasSkin the server sent a skin
         */
        public Entry(
                String nick,
                String tabName,
                String team,
                int ping,
                boolean spectator,
                boolean hasSkin) {
            this.nick = nick;
            this.tabName = tabName;
            this.team = team;
            this.ping = ping;
            this.spectator = spectator;
            this.hasSkin = hasSkin;
        }
    }

    /**
     * The whole Tab list in a single pass, for whoever draws or sorts it. With hundreds of players,
     * asking {@link #tabName}, {@link #ping} and {@link #team} nick by nick costs one lookup per
     * player; here it is a new list per call — keep it and rebuild it per tick, not per frame.
     */
    @Experimental(since = "0.1.16")
    public static List<Entry> list() {
        return Host.INSTANCE.playerList();
    }

    /**
     * How many are in the Tab list (without building the list): to know when to rebuild what was
     * built with {@link #list}.
     */
    @Experimental(since = "0.1.16")
    public static int count() {
        return Host.INSTANCE.playerCount();
    }

    /** The text the server puts above the Tab list (with colors), or null. */
    @Experimental(since = "0.1.16")
    public static String tabHeader() {
        return Host.INSTANCE.tabText(true);
    }

    /** The text below the Tab list, or null. */
    @Experimental(since = "0.1.16")
    public static String tabFooter() {
        return Host.INSTANCE.tabText(false);
    }

    /**
     * The Tab list scoreboard (the number column, like health or kills) of that player, or null
     * without a scoreboard in the list.
     */
    @Experimental(since = "0.1.16")
    public static String listScore(String nick) {
        return Host.INSTANCE.listScore(nick);
    }
}
