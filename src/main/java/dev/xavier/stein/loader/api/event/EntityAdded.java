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
 * An entity joined the client world (spawned by the server, the player on a world change). Entities
 * already in the world when a mod starts listening are not announced again.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class EntityAdded extends Event {

    static final Point<EntityAdded> POINT =
            new Point<>(EntityAdded.class, EntityAdded::new, 0, Profiler.Phase.EVENTS.ordinal());

    Entity entity;

    EntityAdded() {}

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
