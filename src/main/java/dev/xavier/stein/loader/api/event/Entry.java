/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

/** One registered listener of a {@link Point}. */
final class Entry implements Subscription {

    /** Errors logged per listener; the rest are counted but not printed. */
    private static final int REPORTED = 3;

    final Point<?> point;
    final Object listener;
    final int priority;
    final int owner;
    final String ownerId;
    final long seq;
    private int failures;

    Entry(Point<?> point, Object listener, int priority, int owner, String ownerId, long seq) {
        this.point = point;
        this.listener = listener;
        this.priority = priority;
        this.owner = owner;
        this.ownerId = ownerId;
        this.seq = seq;
    }

    /** D14: lower priority first; equal priorities by mod id, then in registration order. */
    boolean after(Entry o) {
        if (priority != o.priority) {
            return priority > o.priority;
        }
        int c = ownerId.compareTo(o.ownerId);
        if (c != 0) {
            return c > 0;
        }
        return seq > o.seq;
    }

    @Override
    public void remove() {
        point.remove(this);
    }

    /** The listener threw: the event goes on to the next one; the error goes to the log. */
    void fail(Throwable t) {
        if (++failures <= REPORTED) {
            Points.host().failed(owner, point.name, listener, t);
        }
    }

    /** How many times the listener threw (for the tests). */
    int failures() {
        return failures;
    }
}
