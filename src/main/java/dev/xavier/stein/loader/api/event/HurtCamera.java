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
 * The camera's roll when the player is hurt, each frame it shakes (world and hand). Change the
 * angle, or cancel for no shake.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.AT,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class HurtCamera extends CancellableEvent {

    static final Point<HurtCamera> POINT =
            new Point<>(HurtCamera.class, HurtCamera::new, 0, Profiler.Phase.HOOKS.ordinal());

    float angle;

    HurtCamera() {}

    void set(float angle) {
        this.angle = angle;
    }

    /** Returns the roll of the shake, in degrees. */
    public float angle() {
        return angle;
    }

    /** Sets the roll of the shake, in degrees. */
    public void angle(float angle) {
        this.angle = angle;
    }
}
