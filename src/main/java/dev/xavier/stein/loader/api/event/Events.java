/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.event.spi.EventHost;

/**
 * Listening to the typed events: one class per point in the game, each with a fixed contract
 * ({@link EventContract}).
 *
 * <pre>
 * Events.on(FovCompute.class, e -&gt; e.fov(e.fov() / 4.0F));
 * Subscription s = Events.on(ChatReceived.class, 500, e -&gt; {
 *     if (e.message().getUnformattedText().startsWith("[ad]")) {
 *         e.cancel();
 *     }
 * });
 * ...
 * s.remove();
 * </pre>
 *
 * <p><b>Order (D14).</b> Lower priority runs first. Without a priority, the listener takes its
 * mod's ({@code "priority"} in steinmod.json, default {@value #DEFAULT_PRIORITY}); equal priorities
 * run in mod id order, then in registration order. The Lens (the Bridge's visual options) listens
 * at {@value #LENS_PRIORITY}: a mod that must act before it uses a lower priority.
 *
 * <p><b>Ownership.</b> A listener belongs to the mod that registered it: when the mod is turned off
 * (by the player, by the server, or because one of its mixins failed), its listeners stop with it,
 * and their time counts for it in F3 and in the profiler.
 *
 * <p><b>Cost.</b> A point nobody listens to costs nothing: the game's hook reads one flag and goes
 * on. The event object is reused for every firing, so keep it only for the call.
 *
 * <p>Register from any thread; the change applies from the next firing.
 */
@Experimental(since = "0.2.0")
public final class Events {

    /** The priority of a listener whose mod declares none (the steinmod.json default). */
    public static final int DEFAULT_PRIORITY = 1000;

    /** The priority the Lens listens at. */
    public static final int LENS_PRIORITY = 0;

    private static final StackWalker WALKER =
            StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private Events() {}

    /**
     * Listens to an event at the mod's priority.
     *
     * @param type the event class (a phase class such as {@code ClientTick.End} where the event has
     *     phases)
     * @param listener called for every firing, on the event's thread ({@link EventContract#thread})
     * @return the handle that removes the listener
     * @throws IllegalArgumentException if the type is not an event point or the listener is null
     */
    public static <E extends Event> Subscription on(
            Class<E> type, EventListener<? super E> listener) {
        return register(type, null, listener, WALKER.getCallerClass());
    }

    /**
     * Listens to an event at a priority of its own (lower runs first).
     *
     * @param type the event class
     * @param priority the order among the listeners of this event
     * @param listener called for every firing
     * @return the handle that removes the listener
     * @throws IllegalArgumentException if the type is not an event point or the listener is null
     */
    public static <E extends Event> Subscription on(
            Class<E> type, int priority, EventListener<? super E> listener) {
        return register(type, priority, listener, WALKER.getCallerClass());
    }

    /** Whether anyone listens to this event now (suspended mods do not count). */
    public static boolean hasListeners(Class<? extends Event> type) {
        return Points.of(type).any();
    }

    private static <E extends Event> Subscription register(
            Class<E> type, Integer priority, EventListener<? super E> listener, Class<?> caller) {
        Point<E> p = Points.of(type);
        EventHost h = Points.host();
        int owner = h.ownerOf(caller);
        int prio = priority != null ? priority : h.priority(owner);
        return p.add(listener, prio, owner, h.ownerId(owner));
    }
}
