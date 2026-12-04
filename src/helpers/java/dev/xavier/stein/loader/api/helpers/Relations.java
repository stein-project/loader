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
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.Subscription;

import net.minecraft.entity.player.EntityPlayer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Who is an ally and who is an enemy, in one place, for all mods. Only data and notices: nothing
 * here protects, hides or paints anyone — that is up to whoever queries it.
 *
 * <p>Three ways to state the relation, each with a source ({@code source}, usually the mod id), so
 * each can erase only what is its own:
 *
 * <ul>
 *   <li><b>Player</b>: {@link #setPlayer}.
 *   <li><b>Group</b>: {@link #setGroup} — applies to everyone in that group ({@link
 *       Players#group}): clan, team, guild, whatever the name. {@link Relation#GROUP} marks your
 *       own group.
 *   <li><b>Provider</b>: {@link #register} — a mod that decides on its own (URL lists, a server's
 *       rules).
 * </ul>
 *
 * <p>Order of precedence in {@link #of}: yourself ({@link Relation#SELF}); the registered player
 * (across sources, enemy beats ally, which beats neutral); the providers, in registration order,
 * the first one to answer; the registered group; and, if there is any registration or provider,
 * {@link Relation#NEUTRAL} — with nothing at all, {@link Relation#NONE}.
 *
 * <p>It can be queried per player every frame: the answer is cached until the next {@link #version}
 * (or one second, because the group comes from the scoreboard). The tick listener is shared and
 * never stops as a whole: the providers and {@link #onChange} listeners of a mod that is turned off
 * are skipped (its providers within a second, as the cached answers expire). When something
 * changes, the listeners of {@link #onChange} hear it at the end of the tick.
 *
 * <p>Built only on the public API: {@link Players} (yourself, the Tab list), {@link PlayerGroups}
 * and {@link ClientTick.End} for the change notice. Call from the game thread.
 */
@Experimental(since = "0.2.0")
public final class Relations {

    /** A mod that decides relations on its own. */
    @FunctionalInterface
    public interface Provider {
        /**
         * The relation this mod sees with the player.
         *
         * @param nick the player
         * @param group the player's group ({@link PlayerGroups#group}), or null
         * @return the relation, or null to leave it to the others
         */
        Relation relationOf(String nick, String group);
    }

    /** How long a computed answer is reused (also by Players). */
    static final long CACHE_NANOS = 1_000_000_000L;

    private static final int WHITE = 0xFFFFFF;

    private static final Map<String, Map<String, Relation>> PLAYERS =
            new HashMap<>(); // lowercase nick -> source -> r
    private static final Map<String, Map<String, Relation>> GROUPS =
            new HashMap<>(); // uppercase group name -> source -> r
    private static final Map<String, Provider> PROVIDERS = new LinkedHashMap<>();

    /** The mod that registered each provider (source -> mod id; absent: none). */
    private static final Map<String, String> PROVIDER_MODS = new HashMap<>();

    /**
     * The mod that last stated a player or group relation under each source (source -> mod id;
     * absent: none): while that mod is off, its relations do not count.
     */
    private static final Map<String, String> SOURCE_MODS = new HashMap<>();

    /** The sources whose mod was already looked for (attributed or found unidentified). */
    private static final Set<String> OWNED = new HashSet<>();

    /** The mods behind the sources and providers (distinct), and which of them ran last time. */
    private static String[] mods = new String[0];

    private static long modsActive;
    private static long modsCheckedAt;

    /** How often {@link #of} looks for a mod turned off or on (the cached answers then drop). */
    private static final long MODS_CHECK_NANOS = 50_000_000L;

    private static final Map<Relation, Integer> COLORS = new EnumMap<>(Relation.class);
    private static final Map<String, Relation> CACHE = new HashMap<>();
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static int version;
    private static int cacheVersion = -1;
    private static long cacheAt;
    private static volatile boolean dirty;
    private static boolean listening;

    static {
        COLORS.put(Relation.NONE, WHITE);
        COLORS.put(Relation.SELF, WHITE);
        COLORS.put(Relation.GROUP, 0x55FF55);
        COLORS.put(Relation.ALLY, 0x5555FF);
        COLORS.put(Relation.ENEMY, 0xFF5555);
        COLORS.put(Relation.NEUTRAL, WHITE);
    }

    /** A change listener and the mod that registered it (or null). */
    private record Listener(Runnable run, String mod) {}

    private Relations() {}

    // --- querying ---

    /** The relation with the player. */
    public static Relation of(String nick) {
        if (nick == null) {
            return Relation.NONE;
        }
        long now = System.nanoTime();
        if (now - modsCheckedAt > MODS_CHECK_NANOS) {
            modsCheckedAt = now;
            checkMods();
        }
        if (cacheVersion != version || now - cacheAt > CACHE_NANOS) {
            CACHE.clear();
            cacheVersion = version;
            cacheAt = now;
        }
        Relation r = CACHE.get(nick);
        if (r == null) {
            r = resolve(nick);
            CACHE.put(nick, r);
        }
        return r;
    }

    /** The relation with the entity: a player by nick; any other entity, {@link Relation#NONE}. */
    public static Relation of(Object entity) {
        return of(entity instanceof EntityPlayer p ? p.getName() : null);
    }

    /** The color chosen for the relation (RGB, no alpha). */
    public static int color(Relation r) {
        return COLORS.getOrDefault(r, WHITE);
    }

    /**
     * Goes up on every change (registration, provider, color, {@link #changed}): whoever caches
     * something checks against it.
     */
    public static int version() {
        return version;
    }

    /** The players registered with this relation (by any source), in lowercase. */
    public static List<String> players(Relation r) {
        List<String> out = new ArrayList<>();
        PLAYERS.forEach(
                (nick, by) -> {
                    if (strongest(by) == r) {
                        out.add(nick);
                    }
                });
        return out;
    }

    /** The groups registered with this relation, in uppercase. */
    public static List<String> groups(Relation r) {
        List<String> out = new ArrayList<>();
        GROUPS.forEach(
                (tag, by) -> {
                    if (strongest(by) == r) {
                        out.add(tag);
                    }
                });
        return out;
    }

    // --- stating ---

    /** Registers (or, with null, removes) the relation with the player, by source. */
    public static void setPlayer(String source, String nick, Relation r) {
        if (nick != null) {
            boolean changed = put(PLAYERS, nick.toLowerCase(Locale.ROOT), source, r);
            if (r != null && (changed || !OWNED.contains(source)) && ownSource(source)) {
                changed = true;
            }
            if (changed) {
                changed();
            }
        }
    }

    /**
     * Registers (or, with null, removes) the relation with the group (free-form name, case
     * insensitive), by source. {@link Relation#GROUP} = your own group.
     */
    public static void setGroup(String source, String tag, Relation r) {
        if (tag != null) {
            boolean changed = put(GROUPS, tag.trim().toUpperCase(Locale.ROOT), source, r);
            if (r != null && (changed || !OWNED.contains(source)) && ownSource(source)) {
                changed = true;
            }
            if (changed) {
                changed();
            }
        }
    }

    /** Removes everything the source registered (players and groups). */
    public static void clear(String source) {
        boolean any = removeSource(PLAYERS, source) | removeSource(GROUPS, source);
        if (any) {
            changed();
        }
    }

    /** Registers (or replaces) the source's provider. */
    public static void register(String source, Provider provider) {
        PROVIDERS.put(source, provider);
        String mod = Callers.caller();
        if (mod == null) {
            PROVIDER_MODS.remove(source);
        } else {
            PROVIDER_MODS.put(source, mod);
        }
        collectMods();
        changed();
    }

    /**
     * Removes the source's provider ({@link #register}).
     *
     * @param source the name given to {@link #register}
     */
    public static void unregister(String source) {
        PROVIDER_MODS.remove(source);
        collectMods();
        if (PROVIDERS.remove(source) != null) {
            changed();
        }
    }

    /** Changes the color of a relation (whoever lets the player choose calls this). */
    public static void setColor(Relation r, int rgb) {
        Integer old = COLORS.put(r, rgb & 0xFFFFFF);
        if (old == null || old != (rgb & 0xFFFFFF)) {
            changed();
        }
    }

    /**
     * Signals that a provider's answers changed (a list was downloaded, an option was toggled): the
     * cached answer is dropped and the {@link #onChange} listeners hear it at the end of the tick.
     */
    public static void changed() {
        version++;
        dirty = true;
    }

    /**
     * Runs {@code listener} at the end of every tick in which anything changed (a registration, a
     * provider, a color, {@link #changed}), on the game thread. It replaces {@code
     * SteinMod.onRelationsChanged}.
     *
     * @param listener what to run
     * @return the handle that removes the listener
     */
    public static Subscription onChange(Runnable listener) {
        Listener l = new Listener(listener, Callers.caller());
        LISTENERS.add(l);
        if (!listening) {
            listening = true;
            Events.on(ClientTick.End.class, Integer.MAX_VALUE, e -> notifyChange());
        }
        return () -> LISTENERS.remove(l);
    }

    private static void notifyChange() {
        if (!dirty) {
            return;
        }
        dirty = false;
        for (Listener l : LISTENERS) {
            if (!Callers.active(l.mod())) {
                continue; // a mod that is off now does not hear it
            }
            try {
                l.run().run();
            } catch (RuntimeException e) {
                Log.of("relations").error("relations listener failed", e);
            }
        }
    }

    // --- internals ---

    /**
     * Records the calling mod as the source's (a relation stated now counts while that mod runs).
     * It walks the stack, so it runs only when a registration changed or the source was never
     * attributed ({@link #OWNED}): a mod re-stating the same relations every tick pays a map put.
     *
     * @return whether the source's mod changed
     */
    private static boolean ownSource(String source) {
        OWNED.add(source);
        String mod = Callers.caller();
        String was = mod == null ? SOURCE_MODS.remove(source) : SOURCE_MODS.put(source, mod);
        if (Objects.equals(was, mod)) {
            return false;
        }
        collectMods();
        return true;
    }

    /** Rebuilds {@link #mods} from the sources and providers (rare: on registering). */
    private static void collectMods() {
        Set<String> all = new LinkedHashSet<>(SOURCE_MODS.values());
        all.addAll(PROVIDER_MODS.values());
        mods = all.toArray(new String[0]);
        modsActive = activeMask();
    }

    /** Which of {@link #mods} run now, one bit each (the first 64). */
    private static long activeMask() {
        long m = 0L;
        String[] ms = mods;
        for (int i = 0; i < ms.length && i < Long.SIZE; i++) {
            if (Callers.active(ms[i])) {
                m |= 1L << i;
            }
        }
        return m;
    }

    /**
     * A mod behind a source or provider was turned off or back on: its relations leave (or come
     * back) now, and the {@link #onChange} listeners hear it, instead of when the cache expires.
     */
    private static void checkMods() {
        long m = activeMask();
        if (m != modsActive) {
            modsActive = m;
            changed();
        }
    }

    /** Whether the source's relations count now (its mod runs, or it has no mod). */
    private static boolean counts(String source) {
        return Callers.active(SOURCE_MODS.get(source));
    }

    private static Relation resolve(String nick) {
        String self = Players.self();
        if (self != null && self.equalsIgnoreCase(nick)) {
            return Relation.SELF;
        }
        Map<String, Relation> by = PLAYERS.get(nick.toLowerCase(Locale.ROOT));
        if (by != null) {
            Relation r = strongest(by); // NONE: only mods that are off said something
            if (r != Relation.NONE) {
                return r;
            }
        }
        String group = PlayerGroups.group(nick);
        for (Map.Entry<String, Provider> p : PROVIDERS.entrySet()) {
            if (!Callers.active(PROVIDER_MODS.get(p.getKey()))) {
                continue; // a mod that is off now: its provider is not asked
            }
            try {
                Relation r = p.getValue().relationOf(nick, group);
                if (r != null) {
                    return r;
                }
            } catch (RuntimeException e) {
                Log.of("relations").error("relation provider failed", e);
            }
        }
        if (group != null) {
            Map<String, Relation> c = GROUPS.get(group.toUpperCase(Locale.ROOT));
            if (c != null) {
                Relation r = strongest(c);
                if (r != Relation.NONE) {
                    return r;
                }
            }
        }
        return PLAYERS.isEmpty() && GROUPS.isEmpty() && PROVIDERS.isEmpty()
                ? Relation.NONE
                : Relation.NEUTRAL;
    }

    /** Across sources: your group, then enemy, ally, neutral. */
    private static Relation strongest(Map<String, Relation> by) {
        Relation best = null;
        for (Map.Entry<String, Relation> e : by.entrySet()) {
            Relation r = e.getValue();
            if (counts(e.getKey()) && (best == null || rank(r) > rank(best))) {
                best = r;
            }
        }
        return best == null ? Relation.NONE : best;
    }

    private static int rank(Relation r) {
        return switch (r) {
            case SELF -> 5;
            case GROUP -> 4;
            case ENEMY -> 3;
            case ALLY -> 2;
            case NEUTRAL -> 1;
            case NONE -> 0;
        };
    }

    private static boolean put(
            Map<String, Map<String, Relation>> map, String key, String source, Relation r) {
        if (r == null) {
            Map<String, Relation> by = map.get(key);
            if (by == null || by.remove(source) == null) {
                return false;
            }
            if (by.isEmpty()) {
                map.remove(key);
            }
            return true;
        }
        return map.computeIfAbsent(key, k -> new HashMap<>()).put(source, r) != r;
    }

    private static boolean removeSource(Map<String, Map<String, Relation>> map, String source) {
        boolean any = false;
        for (var it = map.values().iterator(); it.hasNext(); ) {
            Map<String, Relation> by = it.next();
            any |= by.remove(source) != null;
            if (by.isEmpty()) {
                it.remove();
            }
        }
        return any;
    }
}
