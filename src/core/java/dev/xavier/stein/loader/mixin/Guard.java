/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

/**
 * The switch of each mod's mixin handlers, read by the code the failure guard puts around every
 * handler (D12, {@link HandlerGuard}): while a mod is off, its handlers do nothing (or let the
 * original value through); the first exception a handler throws turns its mod off.
 *
 * <p>The same switch turns a mod's handlers off when the player disables it or a server suspends it
 * (D13). Public because the transformed game classes call it; not part of the API.
 */
public final class Guard {

    /** Receives a mod's first handler failure (the Loader marks it failed and stops its events). */
    public interface Listener {
        void failed(String modId, Throwable error);
    }

    /**
     * One switch per mod with mixins, by {@code BootMod.index}: true while its handlers are off.
     */
    public static boolean[] off = new boolean[0];

    private static String[] ids = new String[0];

    /** Why each mod is off: the failure, the player or the server (bits). */
    private static int[] reasons = new int[0];

    private static final int FAILED = 1;

    private static final int SUSPENDED = 2;

    private static volatile Listener listener;

    /** The last throwable a handler's call to the original operation threw, on this thread. */
    private static final ThreadLocal<Throwable> PASSING = new ThreadLocal<>();

    private Guard() {}

    /** Sets up one switch per mod (launch only). */
    static synchronized void init(String[] modIds) {
        ids = modIds.clone();
        reasons = new int[modIds.length];
        off = new boolean[modIds.length];
    }

    public static void listener(Listener l) {
        listener = l;
    }

    /** The guard's catch: the handler of mod {@code mod} threw {@code error}. */
    public static void fail(Throwable error, int mod) {
        Listener l;
        synchronized (Guard.class) {
            if ((reasons[mod] & FAILED) != 0) {
                return;
            }
            reasons[mod] |= FAILED;
            off[mod] = true;
            l = listener;
        }
        System.out.println(
                "[loader] a mixin of "
                        + ids[mod]
                        + " failed: "
                        + error
                        + ": its mixins are off for this session");
        error.printStackTrace(System.out);
        if (l != null) {
            try {
                l.failed(ids[mod], error);
            } catch (RuntimeException e) {
                System.out.println("[loader] guard listener: " + e);
            }
        }
    }

    /**
     * Marks a throwable the original operation threw inside a handler ({@code Operation.call}, a
     * redirected call): the guard lets it through without blaming the mod.
     */
    public static Throwable pass(Throwable t) {
        PASSING.set(t);
        return t;
    }

    /** Is this the throwable the original operation threw (and so not the mod's)? */
    public static boolean passes(Throwable t) {
        if (PASSING.get() == t) {
            PASSING.remove();
            return true;
        }
        return false;
    }

    /**
     * Turns a mod off for good without an exception of its own (its configuration did not register,
     * a class it targets failed to transform): the switch stays off whatever the player or the
     * server do later.
     */
    static synchronized void refuse(int mod) {
        if (mod >= 0 && mod < reasons.length) {
            reasons[mod] |= FAILED;
            off[mod] = true;
        }
    }

    /** Turns a mod's handlers off or back on (player or server); a failed mod stays off. */
    public static synchronized void suspend(String modId, boolean suspended) {
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(modId)) {
                reasons[i] = suspended ? reasons[i] | SUSPENDED : reasons[i] & ~SUSPENDED;
                off[i] = reasons[i] != 0;
            }
        }
    }

    /** Has this mod mixins applied in this session? */
    public static synchronized boolean has(String modId) {
        for (String id : ids) {
            if (id.equals(modId)) {
                return true;
            }
        }
        return false;
    }
}
