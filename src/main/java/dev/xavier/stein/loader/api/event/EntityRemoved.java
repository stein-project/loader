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
 * An entity left the client world (despawned, killed, out of range, its chunk unloaded).
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class EntityRemoved extends Event {

    static final Point<EntityRemoved> POINT =
            new Point<>(
                    EntityRemoved.class, EntityRemoved::new, 0, Profiler.Phase.EVENTS.ordinal());

    Entity entity;

    EntityRemoved() {}

    void set(Entity entity) {
        this.entity = entity;
    }

    /** Returns the entity. */
    public Entity entity() {
        return entity;
    }
}
