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
 * The camera's angles for this frame (EntityRenderer.orientCamera). Changes turn the view only: the
 * player's own rotation, aim and movement stay. In third person the view turns around the camera,
 * not around the player. What faces the camera follows the turned view (particles, name labels and
 * other sprites); the roll turns the view only, so those stay upright.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class CameraSetup extends Event {

    static final Point<CameraSetup> POINT =
            new Point<>(CameraSetup.class, CameraSetup::new, 0, Profiler.Phase.HOOKS.ordinal());

    float yaw;
    float pitch;
    float roll;
    float partialTicks;

    CameraSetup() {}

    void set(float yaw, float pitch, float roll, float partialTicks) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.roll = roll;
        this.partialTicks = partialTicks;
    }

    /** Returns the view's yaw, in degrees (starts at the view entity's). */
    public float yaw() {
        return yaw;
    }

    /** Sets the view's yaw, in degrees (starts at the view entity's). */
    public void yaw(float yaw) {
        this.yaw = yaw;
    }

    /** Returns the view's pitch. */
    public float pitch() {
        return pitch;
    }

    /** Sets the view's pitch. */
    public void pitch(float pitch) {
        this.pitch = pitch;
    }

    /** Returns the view's roll (starts at 0). */
    public float roll() {
        return roll;
    }

    /** Sets the view's roll (starts at 0). */
    public void roll(float roll) {
        this.roll = roll;
    }

    /** Returns the fraction of the tick. */
    public float partialTicks() {
        return partialTicks;
    }
}
