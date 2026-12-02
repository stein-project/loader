/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.particle.EntityFX;

/**
 * A particle is about to be added (EffectRenderer.addEffect). Cancelled, it never is. Drawing a
 * particle is Stein GFX's: change what is added, not how it is drawn.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class ParticleSpawn extends CancellableEvent {

    static final Point<ParticleSpawn> POINT =
            new Point<>(ParticleSpawn.class, ParticleSpawn::new, 0, Profiler.Phase.HOOKS.ordinal());

    EntityFX particle;

    ParticleSpawn() {}

    void set(EntityFX particle) {
        this.particle = particle;
    }

    @Override
    void clear() {
        this.particle = null;
    }

    /** Returns the particle. */
    public EntityFX particle() {
        return particle;
    }
}
