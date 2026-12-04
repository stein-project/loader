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
 * The player's hit that knocks back is about to stop the sprint and slow the player down
 * (EntityPlayer.attackTargetEntityWithCurrentItem). It is logic: the server sees the result.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.MODIFY, chain = Chain.ALL)
public final class HitSlowdown extends Event {

    static final Point<HitSlowdown> POINT =
            new Point<>(
                    HitSlowdown.class,
                    HitSlowdown::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    boolean keepSprint;
    boolean keepSpeed;

    HitSlowdown() {}

    void set(boolean keepSprint, boolean keepSpeed) {
        this.keepSprint = keepSprint;
        this.keepSpeed = keepSpeed;
    }

    /** Returns keep sprinting through the hit (the game stops it). */
    public boolean keepSprint() {
        return keepSprint;
    }

    /** Sets keep sprinting through the hit (the game stops it). */
    public void keepSprint(boolean keepSprint) {
        this.keepSprint = keepSprint;
    }

    /** Returns also keep the speed the hit takes (x0.6); only with keepSprint. */
    public boolean keepSpeed() {
        return keepSpeed;
    }

    /** Sets also keep the speed the hit takes (x0.6); only with keepSprint. */
    public void keepSpeed(boolean keepSpeed) {
        this.keepSpeed = keepSpeed;
    }
}
