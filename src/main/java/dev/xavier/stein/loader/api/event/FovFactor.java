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
 * The player's field of view factor, every tick, before the game eases the view toward it
 * (AbstractClientPlayer.getFovModifier).
 *
 * <p>Replaces {@code SteinMod.onFovModifier}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class FovFactor extends Event {

    static final Point<FovFactor> POINT =
            new Point<>(FovFactor.class, FovFactor::new, 0, Profiler.Phase.HOOKS.ordinal());

    float factor;

    FovFactor() {}

    void set(float factor) {
        this.factor = factor;
    }

    /** Returns the factor (1 = none; speed, sprint and a drawn bow change it). */
    public float factor() {
        return factor;
    }

    /** Sets the factor (1 = none; speed, sprint and a drawn bow change it). */
    public void factor(float factor) {
        this.factor = factor;
    }
}
