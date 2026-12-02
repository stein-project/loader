/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.world.chunk.Chunk;

/**
 * A chunk is about to leave the client world (ChunkProviderClient.unloadChunk).
 *
 * <p>Not sent for the chunks of a world that is left: drop what you keep per chunk on {@code
 * WorldChanged}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, chain = Chain.ALL)
public final class ChunkUnloaded extends Event {

    static final Point<ChunkUnloaded> POINT =
            new Point<>(
                    ChunkUnloaded.class, ChunkUnloaded::new, 0, Profiler.Phase.EVENTS.ordinal());

    Chunk chunk;

    ChunkUnloaded() {}

    void set(Chunk chunk) {
        this.chunk = chunk;
    }

    @Override
    void clear() {
        this.chunk = null;
    }

    /** Returns the chunk, still in the world. */
    public Chunk chunk() {
        return chunk;
    }
}
