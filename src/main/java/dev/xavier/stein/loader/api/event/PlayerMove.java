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
 * The local player's client-side decisions for this tick are made (EntityPlayerSP.onLivingUpdate
 * read the movement input, applied the item-use slowdown, started or stopped sprinting and flying)
 * and the game is about to move the player with them (the call to {@code super.onLivingUpdate}).
 * What a listener changes on the player here (sprinting, the movement input, {@code
 * sprintToggleTimer}) applies to this tick's movement. It is logic: the server sees the result.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; every listener
 * hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.MODIFY, chain = Chain.ALL)
public final class PlayerMove extends Event {

    static final Point<PlayerMove> POINT =
            new Point<>(
                    PlayerMove.class, PlayerMove::new, Point.OWNED, Profiler.Phase.TICK.ordinal());

    EntityPlayerSP player;

    PlayerMove() {}

    void set(EntityPlayerSP player) {
        this.player = player;
    }

    @Override
    void clear() {
        this.player = null;
    }

    /** Returns the player. */
    public EntityPlayerSP player() {
        return player;
    }
}
