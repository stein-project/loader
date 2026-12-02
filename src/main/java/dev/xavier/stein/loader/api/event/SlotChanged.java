/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.item.ItemStack;

/**
 * The server changed a slot (S2F), already applied.
 *
 * <p>Replaces {@code SteinMod.onSlotChanged}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class SlotChanged extends Event {

    static final Point<SlotChanged> POINT =
            new Point<>(
                    SlotChanged.class,
                    SlotChanged::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    int windowId;
    int slot;
    ItemStack stack;

    SlotChanged() {}

    void set(int windowId, int slot, ItemStack stack) {
        this.windowId = windowId;
        this.slot = slot;
        this.stack = stack;
    }

    @Override
    void clear() {
        this.stack = null;
    }

    /** Returns the window (-1 with slot -1: the item on the cursor). */
    public int windowId() {
        return windowId;
    }

    /** Returns the slot. */
    public int slot() {
        return slot;
    }

    /** Returns the new item, or null. */
    public ItemStack stack() {
        return stack;
    }
}
