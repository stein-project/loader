/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

/**
 * The player's movement input was just read from the keys (EntityPlayerSP.onLivingUpdate), before
 * the game moves the player with it. Changing it changes the movement: it is logic, and the server
 * sees the result.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; each listener gets the value
 * the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class MovementInput extends Event {

    static final Point<MovementInput> POINT =
            new Point<>(MovementInput.class, MovementInput::new, 0, Profiler.Phase.TICK.ordinal());

    net.minecraft.util.MovementInput input;

    MovementInput() {}

    void set(net.minecraft.util.MovementInput input) {
        this.input = input;
    }

    @Override
    void clear() {
        this.input = null;
    }

    /**
     * Returns the game's movement input: change its fields (moveForward, moveStrafe, jump, sneak).
     */
    public net.minecraft.util.MovementInput input() {
        return input;
    }
}
