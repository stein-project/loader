/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.entity.EntityLivingBase;

/**
 * A living entity's health or absorption changed (from the server: metadata for others, the health
 * packet for the player), already applied.
 *
 * <p>Replaces {@code SteinMod.onHealthChanged}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class HealthChanged extends Event {

    static final Point<HealthChanged> POINT =
            new Point<>(
                    HealthChanged.class,
                    HealthChanged::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    EntityLivingBase entity;
    float oldHealth;
    float newHealth;
    float oldAbsorption;
    float newAbsorption;

    HealthChanged() {}

    void set(
            EntityLivingBase entity,
            float oldHealth,
            float newHealth,
            float oldAbsorption,
            float newAbsorption) {
        this.entity = entity;
        this.oldHealth = oldHealth;
        this.newHealth = newHealth;
        this.oldAbsorption = oldAbsorption;
        this.newAbsorption = newAbsorption;
    }

    @Override
    void clear() {
        this.entity = null;
    }

    /** Returns the entity. */
    public EntityLivingBase entity() {
        return entity;
    }

    /** Returns the health before. */
    public float oldHealth() {
        return oldHealth;
    }

    /** Returns the health now. */
    public float newHealth() {
        return newHealth;
    }

    /** Returns the absorption before. */
    public float oldAbsorption() {
        return oldAbsorption;
    }

    /** Returns the absorption now. */
    public float newAbsorption() {
        return newAbsorption;
    }
}
