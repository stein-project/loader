/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.event.spi.EventHost;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * One event point: its listeners in order (lower priority first, then mod id, then registration),
 * the array the firing walks (the suspended owners left out), and the reused event object.
 *
 * <p>Registering, removing and suspending copy the arrays (rare); firing reads one field. With no
 * active listener, {@link #any()} is false and the Loader does not even fill the event. The event
 * object of a game-thread point is reused; a firing inside another firing of the same point (a
 * listener that opens a screen from ScreenOpen) gets a fresh one. Points on other threads keep one
 * per thread.
 */
final class Point<E extends Event> {

    // The point's flags, for the Loader's per-mod accounting (EventHost#enter).
    static final int OWNED = EventHost.OWNED;
    static final int TIMED = EventHost.TIMED;
    static final int SESSION = EventHost.SESSION;
    static final int DRAWS = EventHost.DRAWS;

    private static final Entry[] NONE = new Entry[0];
    private static final List<Point<?>> ALL = new ArrayList<>();

    /** Serializes {@link #refresh} with the host's flags ({@link EventHost#wanted}). */
    private static final Object REFRESH = new Object();

    final Class<E> type;
    final String name;
    final int flags;
    final int profilerPhase;
    final boolean haltOnCancel;
    final boolean gameThread;
    private final Supplier<E> factory;
    private final ThreadLocal<E> perThread;

    /** Every registration, in order. */
    private Entry[] all = NONE;

    /** What fires: {@link #all} without the suspended owners. */
    volatile Entry[] active = NONE;

    private E shared;
    private boolean busy;
    private long seq;

    Point(Class<E> type, Supplier<E> factory, int flags, int profilerPhase) {
        this.type = type;
        this.name = type.getName().substring(type.getPackageName().length() + 1);
        this.factory = factory;
        this.flags = flags;
        this.profilerPhase = profilerPhase;
        EventContract c = type.getAnnotation(EventContract.class);
        if (c == null) {
            throw new IllegalStateException(name + " has no @EventContract");
        }
        this.haltOnCancel = c.chain() != Chain.ALL;
        this.gameThread = c.thread() == EventThread.GAME;
        this.perThread = gameThread ? null : ThreadLocal.withInitial(factory);
        this.shared = gameThread ? factory.get() : null;
        synchronized (ALL) {
            ALL.add(this);
        }
        Points.register(this);
    }

    /** Whether any listener would hear a firing now. */
    boolean any() {
        return active.length != 0;
    }

    // ---- registration ----

    Entry add(EventListener<? super E> listener, int priority, int owner, String ownerId) {
        if (listener == null) {
            throw new IllegalArgumentException(name + ": the listener is null");
        }
        Entry e;
        synchronized (this) {
            e = new Entry(this, listener, priority, owner, ownerId == null ? "" : ownerId, seq++);
            Entry[] a = Arrays.copyOf(all, all.length + 1);
            int i = a.length - 1;
            while (i > 0 && a[i - 1].after(e)) {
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
            int at = -1;
            for (int i = 0; i < all.length; i++) {
                if (all[i] == e) {
                    at = i;
                    break;
                }
            }
            if (at < 0) {
                return;
            }
            Entry[] b = new Entry[all.length - 1];
            System.arraycopy(all, 0, b, 0, at);
            System.arraycopy(all, at + 1, b, at, b.length - at);
            all = b;
        }
        refresh();
    }

    /** Removes every listener of the owner (mod id). */
    void removeOwner(String ownerId) {
        synchronized (this) {
            Entry[] a = all;
            int n = 0;
            Entry[] keep = new Entry[a.length];
            for (Entry e : a) {
                if (!e.ownerId.equals(ownerId)) {
                    keep[n++] = e;
                }
            }
            if (n == a.length) {
                return;
            }
            all = n == 0 ? NONE : Arrays.copyOf(keep, n);
        }
        refresh();
    }

    /**
     * Rebuilds {@link #active} from the suspended owners, and tells the host when it empties or
     * fills.
     */
    void refresh() {
        // One refresh at a time over every point: the host recomputes its flags from all the
        // points, and two threads (un)registering at once must not leave a stale flag behind.
        synchronized (REFRESH) {
            refreshLocked();
        }
    }

    private void refreshLocked() {
        boolean was;
        boolean now;
        synchronized (this) {
            Set<String> off = Points.suspended();
            Entry[] a = all;
            int n = 0;
            Entry[] out = new Entry[a.length];
            for (Entry e : a) {
                if (!off.contains(e.ownerId)) {
                    out[n++] = e;
                }
            }
            was = active.length != 0;
            active = n == 0 ? NONE : Arrays.copyOf(out, n);
            now = n != 0;
        }
        if (was != now) {
            Points.host().wanted(type, now);
        }
    }

    /** Every listener in order, suspended ones included (for the tests and the Loader's lists). */
    synchronized Entry[] entries() {
        return all.clone();
    }

    // ---- firing ----

    /** The event object to fill for this firing; give it back with {@link #end}. */
    E begin() {
        if (!gameThread) {
            E e = perThread.get();
            e.cancelled = false;
            return e;
        }
        E e;
        if (busy) {
            e = factory.get(); // a firing inside a firing of the same point
        } else {
            busy = true;
            e = shared;
        }
        e.cancelled = false;
        return e;
    }

    /** Ends the firing: the event drops its references, and the shared one is free again. */
    void end(E e) {
        e.clear();
        if (e == shared) {
            busy = false;
        }
    }

    /** Hands the event to every active listener in order, by the event's chaining. */
    @SuppressWarnings("unchecked")
    void post(E e) {
        Entry[] a = active;
        EventHost host = Points.host();
        // Off the game thread nothing is accounted: the per-mod owner, times and profile are the
        // game thread's (a chunk build thread or the network must not overwrite them).
        if (!gameThread || flags == 0 && !host.profiling()) {
            for (Entry en : a) {
                try {
                    ((EventListener<E>) en.listener).on(e);
                } catch (Throwable t) {
                    en.fail(t);
                }
                if (haltOnCancel && e.cancelled) {
                    return;
                }
            }
            return;
        }
        // A firing inside a listener (nested) gives the outer listener's owner back at its end.
        long saved = host.save();
        for (Entry en : a) {
            long t0 = host.enter(en.owner, flags);
            try {
                ((EventListener<E>) en.listener).on(e);
            } catch (Throwable t) {
                en.fail(t);
            }
            host.exit(en.owner, flags, profilerPhase, t0);
            if (haltOnCancel && e.cancelled) {
                break;
            }
        }
        host.done(flags, saved);
    }

    /** Every point created so far. */
    static List<Point<?>> all() {
        synchronized (ALL) {
            return new ArrayList<>(ALL);
        }
    }
}
