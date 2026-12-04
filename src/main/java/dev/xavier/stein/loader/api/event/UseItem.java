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
 * The player is about to use the held item (a right click in the air, or after a block did not take
 * the click). Cancelled, nothing is used or sent.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class UseItem extends CancellableEvent {

    static final Point<UseItem> POINT =
            new Point<>(UseItem.class, UseItem::new, Point.OWNED, Profiler.Phase.EVENTS.ordinal());

    ItemStack stack;

    UseItem() {}

    void set(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    void clear() {
        this.stack = null;
    }

    /** Returns the held item. */
    public ItemStack stack() {
        return stack;
    }
}
