/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * A click on a block, before the server. Cancelled, nothing happens (a cancelled right click does
 * not go on to use the held item either).
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class InteractBlock extends CancellableEvent {

    static final Point<InteractBlock> POINT =
            new Point<>(
                    InteractBlock.class,
                    InteractBlock::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    InteractBlock.Click click;
    BlockPos pos;
    EnumFacing face;

    InteractBlock() {}

    void set(InteractBlock.Click click, BlockPos pos, EnumFacing face) {
        this.click = click;
        this.pos = pos;
        this.face = face;
    }

    @Override
    void clear() {
        this.click = null;
        this.pos = null;
        this.face = null;
    }

    /** Returns left (start breaking) or right (use the block). */
    public InteractBlock.Click click() {
        return click;
    }

    /** Returns the block. */
    public BlockPos pos() {
        return pos;
    }

    /** Returns the face clicked. */
    public EnumFacing face() {
        return face;
    }

    /** Which click. */
    public enum Click {
        /** The left click that starts breaking the block. */
        LEFT,
        /** The right click that uses the block (or places the held one). */
        RIGHT
    }
}
