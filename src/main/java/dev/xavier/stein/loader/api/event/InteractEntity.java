/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.entity.Entity;

/**
 * A right click on an entity (both interactions of the game), before the server. Cancelled, nothing
 * is sent.
 *
 * <p>Replaces {@code SteinMod.onInteractEntity}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class InteractEntity extends CancellableEvent {

    static final Point<InteractEntity> POINT =
            new Point<>(
                    InteractEntity.class,
                    InteractEntity::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    Entity target;

    InteractEntity() {}

    void set(Entity target) {
        this.target = target;
    }

    @Override
    void clear() {
        this.target = null;
    }

    /** Returns the entity. */
    public Entity target() {
        return target;
    }
}
