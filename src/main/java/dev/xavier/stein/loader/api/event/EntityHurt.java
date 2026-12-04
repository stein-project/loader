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
 * An entity took damage (the server's status 2), before the client's effect (the red flash, the
 * sound). Every listener hears it, even after one cancels; cancelled, the effect does not play.
 *
 * <p>Replaces {@code SteinMod.onEntityHurt}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it, even
 * after one cancels.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.ALL)
public final class EntityHurt extends CancellableEvent {

    static final Point<EntityHurt> POINT =
            new Point<>(
                    EntityHurt.class,
                    EntityHurt::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    Entity entity;

    EntityHurt() {}

    void set(Entity entity) {
        this.entity = entity;
    }

    @Override
    void clear() {
        this.entity = null;
    }

    /** Returns the entity. */
    public Entity entity() {
        return entity;
    }
}
