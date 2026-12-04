/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Inventory;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;

/**
 * Inventory clicks spread over the ticks: one click per tick in total, the owners (usually mod ids)
 * taking turns, so a mod that moves many items never sends a burst of clicks.
 *
 * <p>Each owner's queue belongs to the window in which the click was asked: another window, or the
 * screen that was open closed (the player's inventory is window 0, open or closed), and what is
 * left of that owner is discarded — a chest slot never lands in another window.
 *
 * <p>The listener is shared and never stops as a whole: the clicks a mod queued are discarded while
 * that mod is turned off (by the player or the server); the other mods' clicks go on.
 *
 * <p>Built only on the public API: {@link ClientTick.End} (after every other listener of the tick)
 * and {@link Inventory#click}. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class ClickQueue {

    /** A click with the window and screen it was asked in, and the mod that asked (or null). */
    private record Pending(
            int windowId, int slot, int button, int mode, boolean screenOpen, String mod) {}

    // One queue per owner; only the game thread touches it.
    private static final LinkedHashMap<String, ArrayDeque<Pending>> QUEUES = new LinkedHashMap<>();

    private static boolean listening;

    private ClickQueue() {}

    /**
     * Queues a click on the current window ({@link Inventory#click}) for a later tick, in the
     * shared queue ("" owner).
     *
     * @param slot the slot, or {@link Inventory#OUTSIDE}
     * @param button the button (or the hotbar position, in {@link Inventory#SWAP})
     * @param mode {@link Inventory#PICKUP}, {@link Inventory#QUICK_MOVE}...
     */
    public static void add(int slot, int button, int mode) {
        add("", slot, button, mode);
    }

    /**
     * The same, in the owner's queue (generally the mod's id): each mod counts and discards only
     * its own clicks. If asked with an inventory screen open, the click is also dropped if it
     * closes.
     *
     * @param owner whose queue (null is the shared one)
     * @param slot the slot, or {@link Inventory#OUTSIDE}
     * @param button the button
     * @param mode the click mode
     */
    public static void add(String owner, int slot, int button, int mode) {
        if (!listening) {
            listening = true;
            Events.on(ClientTick.End.class, Integer.MAX_VALUE, e -> runOne());
        }
        QUEUES.computeIfAbsent(owner == null ? "" : owner, k -> new ArrayDeque<>())
                .add(
                        new Pending(
                                Inventory.windowId(),
                                slot,
                                button,
                                mode,
                                Inventory.isScreenOpen(),
                                Callers.caller()));
    }

    /** How many clicks of the shared queue are still waiting. */
    public static int pending() {
        return pending("");
    }

    /**
     * How many of the owner's clicks are still waiting.
     *
     * @param owner whose queue
     * @return the count
     */
    public static int pending(String owner) {
        ArrayDeque<Pending> q = QUEUES.get(owner == null ? "" : owner);
        return q == null ? 0 : q.size();
    }

    /** Discards the shared queue. */
    public static void clear() {
        clear("");
    }

    /**
     * Discards the owner's clicks still waiting.
     *
     * @param owner whose queue
     */
    public static void clear(String owner) {
        QUEUES.remove(owner == null ? "" : owner);
    }

    /** One click per tick, the owners taking turns. */
    private static void runOne() {
        if (QUEUES.isEmpty()) {
            return;
        }
        int window = Inventory.windowId();
        boolean screen = Inventory.isScreenOpen();
        String turn = null;
        for (var it = QUEUES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ArrayDeque<Pending> q = e.getValue();
            while (!q.isEmpty() && !Callers.active(q.peek().mod())) {
                q.poll(); // a mod that is off now: its clicks go
            }
            Pending c = q.peek();
            if (c == null || c.windowId() != window || c.screenOpen() && !screen) {
                it.remove();
                continue;
            }
            if (turn == null) {
                turn = e.getKey();
            }
        }
        if (turn == null) {
            return;
        }
        ArrayDeque<Pending> q = QUEUES.remove(turn);
        Pending c = q.poll();
        if (!q.isEmpty()) {
            QUEUES.put(turn, q); // to the back: the next tick is for another owner, if any
        }
        Inventory.click(c.slot(), c.button(), c.mode());
    }
}
