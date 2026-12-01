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
 * The frame's field of view (EntityRenderer.getFOVModifier: the world's and the hand's, 2 or 3
 * times a frame). The Lens zoom divides it here at priority {@value Events#LENS_PRIORITY}.
 *
 * <p>Replaces {@code SteinMod.onFov}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class FovCompute extends Event {

    static final Point<FovCompute> POINT =
            new Point<>(FovCompute.class, FovCompute::new, 0, Profiler.Phase.HOOKS.ordinal());

    float fov;
    float partialTicks;
    boolean useFovSetting;

    FovCompute() {}

    void set(float fov, float partialTicks, boolean useFovSetting) {
        this.fov = fov;
        this.partialTicks = partialTicks;
        this.useFovSetting = useFovSetting;
    }

    /** Returns the field of view, in degrees. */
    public float fov() {
        return fov;
    }

    /** Sets the field of view, in degrees. */
    public void fov(float fov) {
        this.fov = fov;
    }

    /** Returns the fraction of the tick. */
    public float partialTicks() {
        return partialTicks;
    }

    /** Returns true for the world's, false for the hand's. */
    public boolean useFovSetting() {
        return useFovSetting;
    }
}
