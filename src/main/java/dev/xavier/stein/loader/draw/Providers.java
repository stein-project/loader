/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.api.draw.Registration;

import java.util.Arrays;

/**
 * The providers of one drawing description, in priority order (lower first; equal priorities in
 * registration order), as an array the renderer walks without allocating.
 *
 * <p>Registering and removing copy the array (rare, game thread); reading is a field read ({@link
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
        private final Providers owner;
        private int failures;

        Entry(Providers owner, Object provider, int priority, long seq) {
            this.owner = owner;
            this.provider = provider;
            this.priority = priority;
            this.seq = seq;
        }

        @Override
        public void remove() {
            owner.remove(this);
        }
    }

    private final String what;
    private final Runnable changed;
    private long seq;

    /** The registrations, in order; read by the renderer. */
    volatile Entry[] items = NONE;

    /**
     * @param what the description's name, for the log
     * @param changed run after every change (the Loader updates what the Bridge asks for)
     */
    Providers(String what, Runnable changed) {
        this.what = what;
        this.changed = changed;
    }

    Registration add(int priority, Object provider) {
        if (provider == null) {
            throw new IllegalArgumentException(what + ": the provider is null");
        }
        Entry e = new Entry(this, provider, priority, seq++);
        synchronized (this) {
            Entry[] a = Arrays.copyOf(items, items.length + 1);
            int i = a.length - 1;
            while (i > 0 && (a[i - 1].priority > priority)) {
                a[i] = a[i - 1];
                i--;
            }
            a[i] = e;
            items = a;
        }
        changed.run();
        return e;
    }

    void remove(Entry e) {
        synchronized (this) {
            Entry[] a = items;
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
            items = b;
        }
        changed.run();
    }

    boolean isEmpty() {
        return items.length == 0;
    }

    /** A provider threw: logged (the first few times), and removed after too many. */
    void fail(Entry e, Throwable t) {
        int n = ++e.failures;
        if (n <= 3) {
            Log.error(
                    "loader", what + " provider " + e.provider.getClass().getName() + " failed", t);
        }
        if (n == MAX_FAILURES) {
            Log.info(
                    "loader",
                    what
                            + " provider "
                            + e.provider.getClass().getName()
                            + " removed after "
                            + n
                            + " errors");
            remove(e);
        }
    }
}
