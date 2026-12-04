/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.api.event.spi.EventHost;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The typed event dispatcher without the game: the order of the listeners (priority, then mod id,
 * then registration), each chaining (ALL, CHAIN, FIRST_WINS), suspending a mod, removing a
 * listener, a listener that throws, a firing inside a firing, the reused event object and the hook
 * flags. Exits 0 when all is well, 1 on failure. Runs on every loader build.
 */
public final class EventsTest {

    private static int failures;

    /** What the host saw (the order of the calls, the owners named). */
    private static final List<String> SEEN = new ArrayList<>();

    private static final List<String> FLAGS = new ArrayList<>();

    private static int errors;

    /** Owners 0 "beta" (priority 1000), 1 "alpha" (1000) and 2 "gamma" (500). */
    private static final String[] IDS = {"beta", "alpha", "gamma"};

    private static final int[] PRIORITIES = {1000, 1000, 500};

    /** The owner the next Events.on belongs to (as the Loader knows it while a mod runs). */
    private static int current = -1;

    /** The owner whose listener runs now, kept by the test host (enter, save, done). */
    private static int running = -1;

    public static void main(String[] args) {
        EventBus bus = EventBus.get();
        bus.host(
                new EventHost() {
                    @Override
                    public int ownerOf(Class<?> caller) {
                        return current;
                    }

                    @Override
                    public String ownerId(int owner) {
                        return owner < 0 ? "" : IDS[owner];
                    }

                    @Override
                    public int priority(int owner) {
                        return owner < 0 ? 1000 : PRIORITIES[owner];
                    }

                    @Override
                    public void failed(int owner, String event, Object l, Throwable e) {
                        errors++;
                    }

                    @Override
                    public void wanted(Class<?> type, boolean any) {
                        FLAGS.add(type.getSimpleName() + "=" + any);
                    }

                    // The owner running now, as the Loader's host keeps it (ModTimes.current).
                    @Override
                    public long enter(int owner, int flags) {
                        if ((flags & OWNED) != 0) {
                            running = owner;
                        }
                        return 0L;
                    }

                    @Override
                    public long save() {
                        return running;
                    }

                    @Override
                    public void done(int flags, long saved) {
                        running = (int) saved;
                    }
                });

        order(bus);
        chain(bus);
        firstWins(bus);
        all(bus);
        suspension(bus);
        removal(bus);
        throwing(bus);
        reentrancy(bus);
        reuse(bus);
        nestedOwner(bus);
        clearedAfter(bus);
        notAPoint();

        if (failures > 0) {
            System.out.println(failures + " failure(s)");
            System.exit(1);
        }
        System.out.println("events: all checks passed");
    }

    /** Lower priority first; equal priorities by mod id; then registration order. */
    private static void order(EventBus bus) {
        List<Subscription> subs = new ArrayList<>();
        current = 0; // beta, 1000
        subs.add(Events.on(FovCompute.class, e -> SEEN.add("beta")));
        current = 1; // alpha, 1000
        subs.add(Events.on(FovCompute.class, e -> SEEN.add("alpha1")));
        subs.add(Events.on(FovCompute.class, e -> SEEN.add("alpha2")));
        current = 2; // gamma, 500
        subs.add(Events.on(FovCompute.class, e -> SEEN.add("gamma")));
        current = 0;
        subs.add(Events.on(FovCompute.class, 10, e -> SEEN.add("beta-early")));
        current = -1;
        subs.add(bus.register(FovCompute.class, e -> SEEN.add("lens"), 0, -1, "steinbridge"));
        SEEN.clear();
        bus.fovCompute(70.0F, 0.0F, true);
        check("order", "lens beta-early gamma alpha1 alpha2 beta", String.join(" ", SEEN));
        check(
                "listeners as listed",
                "[steinbridge:0, beta:10, gamma:500, alpha:1000, alpha:1000, beta:1000]",
                bus.listeners(FovCompute.class).toString());
        for (Subscription s : subs) {
            s.remove();
        }
        check("all removed", "false", String.valueOf(bus.any(FovCompute.class)));
    }

    /** CHAIN: each gets the value the one before left; a cancel ends it. */
    private static void chain(EventBus bus) {
        Subscription a = Events.on(FovCompute.class, 1, e -> e.fov(e.fov() / 2.0F));
        Subscription b = Events.on(FovCompute.class, 2, e -> e.fov(e.fov() + 1.0F));
        check("chained value", "36.0", String.valueOf(bus.fovCompute(70.0F, 0.0F, true)));
        a.remove();
        b.remove();
        check(
                "no listener: the game's value",
                "70.0",
                String.valueOf(bus.fovCompute(70.0F, 0, true)));

        SEEN.clear();
        Subscription c = Events.on(ChatSend.class, 1, e -> e.message(e.message() + "!"));
        Subscription d =
                Events.on(
                        ChatSend.class,
                        2,
                        e -> {
                            if (e.message().startsWith("/secret")) {
                                e.cancel();
                            }
                        });
        Subscription x = Events.on(ChatSend.class, 3, e -> SEEN.add("after:" + e.message()));
        check("chain changes", "hi!", bus.chatSend("hi"));
        check("chain cancel: null", "null", String.valueOf(bus.chatSend("/secret")));
        check("after a cancel, the rest do not hear", "after:hi!", String.join(" ", SEEN));
        c.remove();
        d.remove();
        x.remove();

        Subscription h = Events.on(HotbarSelect.class, e -> e.cancel());
        check(
                "a cancelled slot change keeps the previous",
                "2",
                String.valueOf(bus.hotbarSelect(2, 5)));
        h.remove();
    }

    /** FIRST_WINS: the first that cancels ends it. */
    private static void firstWins(EventBus bus) {
        SEEN.clear();
        Subscription a = Events.on(WindowClick.class, 1, e -> SEEN.add("a"));
        Subscription b =
                Events.on(
                        WindowClick.class,
                        2,
                        e -> {
                            SEEN.add("b");
                            if (e.slot() == 5) {
                                e.cancel();
                            }
                        });
        Subscription c = Events.on(WindowClick.class, 3, e -> SEEN.add("c"));
        check("cancelled", "true", String.valueOf(bus.windowClick(0, 5, 0, 0)));
        check("the one after does not hear", "a b", String.join(" ", SEEN));
        SEEN.clear();
        check("not cancelled", "false", String.valueOf(bus.windowClick(0, 6, 0, 0)));
        check("everyone hears", "a b c", String.join(" ", SEEN));
        a.remove();
        b.remove();
        c.remove();
    }

    /** ALL: everyone hears, even after a cancel; the cancel sticks. */
    private static void all(EventBus bus) {
        SEEN.clear();
        Subscription a = Events.on(EntityHurt.class, 1, e -> e.cancel());
        Subscription b = Events.on(EntityHurt.class, 2, e -> SEEN.add("b:" + e.isCancelled()));
        // by name: its parameter is a game class, obfuscated in the jars the test runs with
        check("cancelled", "true", String.valueOf(call(bus, "entityHurt")));
        check("heard after the cancel", "b:true", String.join(" ", SEEN));
        a.remove();
        b.remove();
    }

    /** A suspended mod's listeners stop, and come back; the hook flag follows. */
    private static void suspension(EventBus bus) {
        SEEN.clear();
        FLAGS.clear();
        current = 1;
        Subscription a = Events.on(ClientTick.End.class, e -> SEEN.add("alpha"));
        current = 0;
        Subscription b = Events.on(ClientTick.End.class, e -> SEEN.add("beta"));
        current = -1;
        bus.clientTickEnd();
        bus.suspend(Set.of("alpha"));
        bus.clientTickEnd();
        bus.suspend(Set.of("alpha", "beta"));
        check("nobody active", "false", String.valueOf(bus.any(ClientTick.End.class)));
        bus.clientTickEnd();
        bus.suspend(Collections.emptySet());
        bus.clientTickEnd();
        check("suspended skipped", "alpha beta beta alpha beta", String.join(" ", SEEN));
        check("flags", "[End=true, End=false, End=true]", FLAGS.toString());
        a.remove();
        b.remove();
    }

    /** Removing a listener from inside a firing: that firing still reaches the others. */
    private static void removal(EventBus bus) {
        SEEN.clear();
        Subscription[] self = new Subscription[1];
        self[0] =
                Events.on(
                        ClientTick.Start.class,
                        1,
                        e -> {
                            SEEN.add("once");
                            self[0].remove();
                        });
        Subscription b = Events.on(ClientTick.Start.class, 2, e -> SEEN.add("b"));
        bus.clientTickStart();
        bus.clientTickStart();
        check("removed itself", "once b b", String.join(" ", SEEN));
        self[0].remove(); // again: nothing
        b.remove();
    }

    /** A listener that throws: logged, and the others still hear. */
    private static void throwing(EventBus bus) {
        SEEN.clear();
        int before = errors;
        Subscription a =
                Events.on(
                        ClientTick.Start.class,
                        1,
                        e -> {
                            throw new IllegalStateException("test");
                        });
        Subscription b = Events.on(ClientTick.Start.class, 2, e -> SEEN.add("b"));
        bus.clientTickStart();
        check("the next one hears", "b", String.join(" ", SEEN));
        check("reported", "1", String.valueOf(errors - before));
        a.remove();
        b.remove();
    }

    /** A firing inside a firing of the same point gets its own event object. */
    private static void reentrancy(EventBus bus) {
        SEEN.clear();
        Subscription a =
                Events.on(
                        ChatSend.class,
                        e -> {
                            if (e.message().equals("outer")) {
                                SEEN.add("inner=" + bus.chatSend("inner"));
                            }
                            SEEN.add(e.message());
                        });
        check("outer value kept", "outer", bus.chatSend("outer"));
        check("both seen", "inner inner=inner outer", String.join(" ", SEEN));
        a.remove();
    }

    /** One event object per point, reused. */
    private static void reuse(EventBus bus) {
        Object[] seen = new Object[2];
        int[] n = {0};
        Subscription a = Events.on(FrameEnd.class, e -> seen[n[0]++] = e);
        bus.frameEnd();
        bus.frameEnd();
        check("the same object", "true", String.valueOf(seen[0] == seen[1] && seen[0] != null));
        a.remove();
    }

    /**
     * A firing inside a listener runs its listeners as their owners, and gives the outer listener's
     * owner back when it ends; after the outer firing, nobody runs.
     */
    private static void nestedOwner(EventBus bus) {
        SEEN.clear();
        current = 2; // gamma
        Subscription inner = Events.on(ClientTick.Start.class, e -> SEEN.add("inner=" + running));
        current = 0; // beta
        Subscription outer =
                Events.on(
                        ChatSend.class,
                        e -> {
                            SEEN.add("before=" + running);
                            bus.clientTickStart();
                            SEEN.add("after=" + running);
                        });
        current = -1;
        bus.chatSend("x");
        check("nested owners", "before=0 inner=2 after=0", String.join(" ", SEEN));
        check("owner after the firing", "-1", String.valueOf(running));
        inner.remove();
        outer.remove();
    }

    /** The value is read before the event is cleared, and the event keeps no reference after. */
    private static void clearedAfter(EventBus bus) {
        ChatSend[] seen = new ChatSend[1];
        Subscription a =
                Events.on(
                        ChatSend.class,
                        e -> {
                            seen[0] = e;
                            e.message(e.message() + "!");
                        });
        check("value read before the clear", "hi!", bus.chatSend("hi"));
        check("cleared at the end", "null", String.valueOf(seen[0].message()));
        a.remove();
    }

    /** A holder class is not a point. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void notAPoint() {
        try {
            Events.on((Class) ClientTick.class, e -> {});
            check("holder refused", "refused", "accepted");
        } catch (IllegalArgumentException e) {
            check("holder refused", "refused", "refused");
        }
    }

    /** Calls a one-argument firing method by name, with null. */
    private static Object call(EventBus bus, String name) {
        for (java.lang.reflect.Method m : EventBus.class.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == 1) {
                try {
                    return m.invoke(bus, new Object[] {null});
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no " + name);
    }

    private static void check(String what, String expected, String actual) {
        if (!expected.equals(actual)) {
            failures++;
            System.out.println(
                    "FAIL " + what + ": expected [" + expected + "], got [" + actual + "]");
        }
    }
}
