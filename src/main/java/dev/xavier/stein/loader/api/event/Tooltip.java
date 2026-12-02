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

import java.util.List;

/**
 * An item's tooltip lines were built (every ItemStack.getTooltip: a screen's tooltip, the creative
 * search). Runs every frame while a tooltip shows: answer quickly.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; each listener gets the value
 * the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class Tooltip extends Event {

    static final Point<Tooltip> POINT =
            new Point<>(Tooltip.class, Tooltip::new, 0, Profiler.Phase.EVENTS.ordinal());

    ItemStack stack;
    List<String> lines;
    boolean advanced;

    Tooltip() {}

    void set(ItemStack stack, List<String> lines, boolean advanced) {
        this.stack = stack;
        this.lines = lines;
        this.advanced = advanced;
    }

    @Override
    void clear() {
        this.stack = null;
        this.lines = null;
    }

    /** Returns the item. */
    public ItemStack stack() {
        return stack;
    }

    /** Returns the lines (formatted text): add, remove or change them. */
    public List<String> lines() {
        return lines;
    }

    /** Returns advanced tooltips (F3+H) are on. */
    public boolean advanced() {
        return advanced;
    }
}
