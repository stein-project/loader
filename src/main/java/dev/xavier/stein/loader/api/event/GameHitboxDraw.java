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
 * The game's own F3+B box of an entity is about to be drawn (only while F3+B is on). Cancelled, it
 * is not (a mod that draws its own boxes).
 *
 * <p>Replaces {@code SteinMod.onHideGameHitbox}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
public final class GameHitboxDraw extends CancellableEvent {

    static final Point<GameHitboxDraw> POINT =
            new Point<>(
                    GameHitboxDraw.class, GameHitboxDraw::new, 0, Profiler.Phase.HOOKS.ordinal());

    Entity entity;

    GameHitboxDraw() {}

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
