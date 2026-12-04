/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Who owns what a mod registers (listeners, drawing descriptions, HUD elements, keys): the index of
 * the mod's instance in the Loader's array, known from the moment its constructor runs.
 *
 * <p>The owner of a registration is the instance whose code is running for the Loader ({@link
 * ModTimes#current}: its constructor, one of its callbacks or owned listeners), or else the
 * instance whose entry class's package holds the class that registers. The API's helpers ({@code
 * api.helpers}) belong to nobody: they are shared by every mod and never stop as a whole; each
 * helper drops what a turned-off mod asked of it ({@code Mods.caller}, {@code Mods.isActive}).
 *
 * <p>Also the drawing descriptions' way into the per-mod times ({@link #charge}, {@link #profile}).
 */
public final class Owners {

    private static final String HELPERS = "dev.xavier.stein.loader.api.helpers.";
    private static final String LOADER = "dev.xavier.stein.loader.";
    private static final String BRIDGE = "dev.xavier.stein.bridge.";

    private static final StackWalker WALKER =
            StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** The mod of each instance, in the Loader's order (grows while the mods are constructed). */
    private static ModInfo[] mods = new ModInfo[0];

    /** The package of each instance's entry class, with a trailing dot ("" for none). */
    private static String[] packages = new String[0];

    /**
     * The thread the mods are constructed on, the game's: {@link ModTimes#current} is only written
     * there, so only there does it say whose code is running.
     */
    private static volatile Thread gameThread;

    /** The mods (ids) turned off now: by the player, by the server, or a failed mixin handler. */
    private static volatile Set<String> off = Collections.emptySet();

    private Owners() {}

    // ---- loading ----

    /**
     * The instance at {@code index} of mod {@code m} is about to be constructed from {@code entry}:
     * what its constructor registers is its.
     */
    static void constructing(int index, ModInfo m, String entry) {
        gameThread = Thread.currentThread();
        if (mods.length <= index) {
            mods = Arrays.copyOf(mods, index + 1);
            packages = Arrays.copyOf(packages, index + 1);
        }
        mods[index] = m;
        int dot = entry.lastIndexOf('.');
        packages[index] = dot < 0 ? "" : entry.substring(0, dot + 1);
        ModTimes.current = index;
    }

    /** The constructor returned (or threw). */
    static void constructed() {
        ModTimes.current = -1;
    }

    /**
     * The instances from {@code index} on did not start (their mod failed): the indexes go to the
     * next mod, so nothing may stay theirs.
     */
    static void dropFrom(int index) {
        if (index < mods.length) {
            mods = Arrays.copyOf(mods, index);
            packages = Arrays.copyOf(packages, index);
        }
        ModTimes.forget(index);
    }

    /** The number of instances. */
    static int count() {
        return mods.length;
    }

    /** The mod of the instance at index i. */
    static ModInfo mod(int i) {
        return mods[i];
    }

    // ---- who registers ----

    /**
     * The owner of a registration made now from {@code caller}: an instance index, or -1 (the
     * Loader, the Bridge, the helpers, or a class of no mod).
     */
    public static int ownerOf(Class<?> caller) {
        if (caller != null && caller.getName().startsWith(HELPERS)) {
            return -1; // shared by every mod: never stops as a whole
        }
        int current = ModTimes.current;
        if (current >= 0 && current < mods.length) {
            return current; // the mod's constructor or one of its callbacks
        }
        return byClass(caller);
    }

    /** The instance whose entry package holds the class, or -1. */
    static int byClass(Class<?> c) {
        if (c == null) {
            return -1;
        }
        String name = c.getName();
        if (name.startsWith(LOADER) || name.startsWith(BRIDGE)) {
            return -1;
        }
        String[] p = packages;
        for (int i = 0; i < p.length; i++) {
            if (!p[i].isEmpty() && name.startsWith(p[i])) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The id of the mod calling into the API now: the first class on the stack that belongs to a
     * mod, or else the mod whose code the Loader is running; null for none.
     */
    static String callerId() {
        Optional<Integer> found =
                WALKER.walk(
                        s ->
                                s.map(f -> byClass(f.getDeclaringClass()))
                                        .filter(i -> i >= 0)
                                        .findFirst());
        // Off the game thread (the network thread's PacketIn) the game thread's current mod says
        // nothing about this caller: unidentified.
        int i = found.orElse(Thread.currentThread() == gameThread ? ModTimes.current : -1);
        return i >= 0 && i < mods.length ? mods[i].id : null;
    }

    /** The owner's mod id ("" for none). */
    public static String id(int owner) {
        return owner < 0 || owner >= mods.length ? "" : mods[owner].id;
    }

    /** The owner's priority (steinmod.json), or {@code fallback} for none. */
    public static int priority(int owner, int fallback) {
        return owner < 0 || owner >= mods.length ? fallback : mods[owner].priority();
    }

    // ---- turned off ----

    /** The mods turned off now (ids), from the Loader. */
    static void off(Set<String> ids) {
        off = Collections.unmodifiableSet(new HashSet<>(ids));
    }

    /** The mods turned off now (ids). */
    public static Set<String> off() {
        return off;
    }

    /** Whether the mod is loaded and not turned off now. */
    static boolean isActive(String id) {
        if (id == null || off.contains(id)) {
            return false;
        }
        for (ModInfo m : mods) {
            if (m.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    // ---- time ----

    /** Time of the owner's code, for F3 and the profiler (a once-per-frame point). */
    public static void charge(int owner, int phase, long nanos) {
        if (owner >= 0) {
            ModTimes.add(owner, phase, nanos);
        }
    }

    /** Time of the owner's code, for the profiler only (a per-entity or per-item point). */
    public static void profile(int owner, int phase, long nanos) {
        if (owner >= 0 && ModProfile.active) {
            ModProfile.add(owner, phase, nanos);
        }
    }

    /** The owner whose drawing calls the profiler counts now (-1: none). */
    public static void drawing(int owner) {
        if (ModProfile.active) {
            ModProfile.drawOwner = owner;
        }
    }
}
