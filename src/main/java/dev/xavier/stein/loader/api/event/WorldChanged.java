/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.multiplayer.WorldClient;

/**
 * The client world changed: joining a server or a singleplayer world, a dimension change, leaving
 * to the menus (Minecraft.loadWorld). The new world is already set and the player has not spawned
 * in it yet. Everything kept about the old world (entities, chunks) is gone with it: no
 * EntityRemoved or ChunkUnloaded is sent for them.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class WorldChanged extends Event {

    static final Point<WorldChanged> POINT =
            new Point<>(
                    WorldChanged.class,
                    WorldChanged::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    WorldClient previous;
    WorldClient world;

    WorldChanged() {}

    void set(WorldClient previous, WorldClient world) {
        this.previous = previous;
        this.world = world;
    }

    @Override
    void clear() {
        this.previous = null;
        this.world = null;
    }

    /** Returns the world left, or null. */
    public WorldClient previous() {
        return previous;
    }

    /** Returns the world now, or null (back to the menus). */
    public WorldClient world() {
        return world;
    }
}
