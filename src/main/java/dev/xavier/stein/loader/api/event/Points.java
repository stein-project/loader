/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.event.spi.EventHost;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The points by event class, the suspended owners and the Loader's host. */
final class Points {

    private static final Map<Class<?>, Point<?>> BY_TYPE = new ConcurrentHashMap<>();

    /** What runs without the Loader (the unit tests): nobody owns anything. */
    private static final EventHost NO_HOST = new EventHost() {};

    private static volatile EventHost host = NO_HOST;
    private static volatile Set<String> suspended = Collections.emptySet();

    private Points() {}

    static void register(Point<?> p) {
        BY_TYPE.put(p.type, p);
    }

    /** The point of an event class (initializing the class, which creates it). */
    @SuppressWarnings("unchecked")
    static <E extends Event> Point<E> of(Class<E> type) {
        if (type == null) {
            throw new IllegalArgumentException("the event type is null");
        }
        Point<?> p = BY_TYPE.get(type);
        if (p == null) {
            try {
                Class.forName(type.getName(), true, type.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalArgumentException(type.getName() + " cannot be loaded", e);
            }
            p = BY_TYPE.get(type);
        }
        if (p == null) {
            throw new IllegalArgumentException(
                    type.getName()
                            + " is not an event point (listen to one of its phases, such as"
                            + " ClientTick.End)");
        }
        return (Point<E>) p;
    }

    static EventHost host() {
        return host;
    }

    static void host(EventHost h) {
        host = h == null ? NO_HOST : h;
    }

    static Set<String> suspended() {
        return suspended;
    }

    /** The owners (mod ids) whose listeners stop firing; every point is rebuilt. */
    static void suspend(Set<String> ids) {
        suspended = ids == null ? Collections.emptySet() : new HashSet<>(ids);
        for (Point<?> p : Point.all()) {
            p.refresh();
        }
    }
}
