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
 * An entity died (the server's status 3), before the death animation.
 *
 * <p>Replaces {@code SteinMod.onEntityDeath}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, chain = Chain.ALL)
public final class EntityDeath extends Event {

    static final Point<EntityDeath> POINT =
            new Point<>(
                    EntityDeath.class,
                    EntityDeath::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    Entity entity;

    EntityDeath() {}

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
