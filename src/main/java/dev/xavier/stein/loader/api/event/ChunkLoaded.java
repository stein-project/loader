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
 * A whole chunk's data arrived from the server and was filled in (both chunk packets), on the game
 * thread. Fires again when the server resends a whole chunk; an update of only some of its sections
 * does not fire it (the block changes show in the chunk as usual).
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class ChunkLoaded extends Event {

    static final Point<ChunkLoaded> POINT =
            new Point<>(ChunkLoaded.class, ChunkLoaded::new, 0, Profiler.Phase.EVENTS.ordinal());

    Chunk chunk;

    ChunkLoaded() {}

    void set(Chunk chunk) {
        this.chunk = chunk;
    }

    @Override
    void clear() {
        this.chunk = null;
    }

    /** Returns the chunk, filled in. */
    public Chunk chunk() {
        return chunk;
    }
}
