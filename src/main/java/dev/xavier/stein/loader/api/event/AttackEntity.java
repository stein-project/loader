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
 * The player's click hit an entity, before the attack goes to the server (the arm already swung).
 * Cancelled, nothing is sent.
 *
 * <p>Replaces {@code SteinMod.onAttackEntity}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class AttackEntity extends CancellableEvent {

    static final Point<AttackEntity> POINT =
            new Point<>(
                    AttackEntity.class,
                    AttackEntity::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    Entity target;

    AttackEntity() {}

    void set(Entity target) {
        this.target = target;
    }

    @Override
    void clear() {
        this.target = null;
    }

    /** Returns the entity hit. */
    public Entity target() {
        return target;
    }
}
