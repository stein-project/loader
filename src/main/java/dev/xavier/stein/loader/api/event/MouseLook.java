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
 * The mouse is about to turn the player's view this frame (both calls of EntityPlayerSP.setAngles
 * in EntityRenderer.updateCameraAndRender, the smooth camera's too). Change the turn, or cancel to
 * not turn this frame. Runs every frame: answer quickly.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.MODIFY, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class MouseLook extends CancellableEvent {

    static final Point<MouseLook> POINT =
            new Point<>(MouseLook.class, MouseLook::new, 0, Profiler.Phase.INPUT.ordinal());

    float yaw;
    float pitch;

    MouseLook() {}

    void set(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /** Returns the frame's horizontal turn, in the game's units (EntityPlayerSP.setAngles). */
    public float yaw() {
        return yaw;
    }

    /** Sets the frame's horizontal turn, in the game's units (EntityPlayerSP.setAngles). */
    public void yaw(float yaw) {
        this.yaw = yaw;
    }

    /** Returns the frame's vertical turn. */
    public float pitch() {
        return pitch;
    }

    /** Sets the frame's vertical turn. */
    public void pitch(float pitch) {
        this.pitch = pitch;
    }
}
