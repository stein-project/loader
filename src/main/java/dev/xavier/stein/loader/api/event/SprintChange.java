/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.entity.EntityPlayerSP;

/**
 * The player's sprinting changed since the last tick (checked once per tick, at the end of the
 * living update, before the server is told). Change it, or cancel to keep the previous state. It is
 * logic: the server sees the result.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.POST,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class SprintChange extends CancellableEvent {

    static final Point<SprintChange> POINT =
            new Point<>(
                    SprintChange.class,
                    SprintChange::new,
                    Point.OWNED,
                    Profiler.Phase.TICK.ordinal());

    EntityPlayerSP player;
    boolean sprinting;

    SprintChange() {}

    void set(EntityPlayerSP player, boolean sprinting) {
        this.player = player;
        this.sprinting = sprinting;
    }

    @Override
    void clear() {
        this.player = null;
    }

    /** Returns the player. */
    public EntityPlayerSP player() {
        return player;
    }

    /** Returns whether the player sprints now. */
    public boolean sprinting() {
        return sprinting;
    }

    /** Sets whether the player sprints now. */
    public void sprinting(boolean sprinting) {
        this.sprinting = sprinting;
    }
}
