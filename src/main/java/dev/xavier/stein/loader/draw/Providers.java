/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.Owners;
import dev.xavier.stein.loader.api.draw.Registration;

import java.util.Arrays;
import java.util.Set;

/**
 * The providers of one drawing description, in priority order (lower first; equal priorities in
 * registration order), as an array the renderer walks without allocating.
 *
 * <p>Each registration belongs to the mod that made it ({@link Owners#ownerOf}): while that mod is
 * off (by the player, by the server, or a failed mixin handler) its providers leave {@link #items},
 * so a turned-off mod costs nothing per frame, and an empty description makes the Bridge stop
 * asking.
 *
 * <p>Registering, removing and suspending copy the arrays (rare); reading is a field read ({@link
 * #items}), so a walk sees a consistent array even if a provider removes itself. A provider that
 * keeps throwing is taken out after {@link #MAX_FAILURES} errors, with the reason in the log: a
 * broken mod must not cost every frame an exception.
 */
final class Providers {

    /** Errors after which a provider is removed. */
    static final int MAX_FAILURES = 20;

    private static final Entry[] NONE = new Entry[0];

    /** One registration. */
    static final class Entry implements Registration {
        final Object provider;
        final int priority;
        final long seq;

        /** The owner's instance index (Owners), or -1. */
        final int owner;

        /** The owner's mod id ("" for none). */
        final String ownerId;

        private final Providers list;
        private int failures;

        Entry(Providers list, Object provider, int priority, long seq, int owner) {
            this.list = list;
            this.provider = provider;
            this.priority = priority;
            this.seq = seq;
            this.owner = owner;
            this.ownerId = Owners.id(owner);
        }

        @Override
        public void remove() {
            list.remove(this);
        }
    }

    final String what;
    private final Runnable changed;
    private long seq;

    /** Every registration, in order. */
    private Entry[] all = NONE;

    /** The registrations of the mods that are on, in order; read by the renderer. */
    volatile Entry[] items = NONE;

    /**
     * @param what the description's name, for the log
     * @param changed run after every change (the Loader updates what the Bridge asks for)
     */
    Providers(String what, Runnable changed) {
        this.what = what;
        this.changed = changed;
    }

    Registration add(int priority, Object provider, int owner) {
        if (provider == null) {
            throw new IllegalArgumentException(what + ": the provider is null");
        }
        Entry e;
        synchronized (this) {
            e = new Entry(this, provider, priority, seq++, owner);
            Entry[] a = Arrays.copyOf(all, all.length + 1);
            int i = a.length - 1;
            while (i > 0 && (a[i - 1].priority > priority)) {
                a[i] = a[i - 1];
                i--;
            }
            a[i] = e;
            all = a;
        }
        refresh();
        return e;
    }

    void remove(Entry e) {
        synchronized (this) {
            Entry[] a = all;
            int at = -1;
            for (int i = 0; i < a.length; i++) {
                if (a[i] == e) {
                    at = i;
                    break;
                }
            }
            if (at < 0) {
                return;
            }
            Entry[] b = new Entry[a.length - 1];
            System.arraycopy(a, 0, b, 0, at);
            System.arraycopy(a, at + 1, b, at, b.length - at);
            all = b;
        }
        refresh();
    }

    /** Removes every registration of the owner (a mod that failed while starting). */
    void removeOwner(String ownerId) {
        synchronized (this) {
            all = Arrays.stream(all).filter(e -> !e.ownerId.equals(ownerId)).toArray(Entry[]::new);
        }
        refresh();
    }

    /** Rebuilds {@link #items} without the mods that are off now ({@link Owners#off}). */
    void refresh() {
        Set<String> off = Owners.off();
        synchronized (this) {
            Entry[] a = all;
            int n = 0;
            Entry[] out = new Entry[a.length];
            for (Entry e : a) {
                if (!off.contains(e.ownerId)) {
                    out[n++] = e;
                }
            }
            items = n == 0 ? NONE : Arrays.copyOf(out, n);
        }
        changed.run();
    }

    boolean isEmpty() {
        return items.length == 0;
    }

    /** Every registration, turned-off ones included, as "ownerId:priority" (for the tests). */
    synchronized String[] owners() {
        return Arrays.stream(all).map(e -> e.ownerId + ":" + e.priority).toArray(String[]::new);
    }

    /** A provider threw: logged (the first few times), and removed after too many. */
    void fail(Entry e, Throwable t) {
        int n = ++e.failures;
        if (n <= 3) {
            Log.error("loader", failure(e), t);
        }
        if (n == MAX_FAILURES) {
            Log.info("loader", failure(e) + " " + n + " times: removed");
            remove(e);
        }
    }

    private String failure(Entry e) {
        String who = e.ownerId.isEmpty() ? "" : " of " + e.ownerId;
        return what + " provider " + e.provider.getClass().getName() + who + " failed";
    }
}
