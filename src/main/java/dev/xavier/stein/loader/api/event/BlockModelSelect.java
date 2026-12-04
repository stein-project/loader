/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The model of a marked block ({@code Game.watchBlockModel}) as its chunk is built, on the chunk
 * build threads, several at once: the listener must be thread-safe and fast. The chunk keeps the
 * result until it is rebuilt. For fixed rules prefer {@code BlockModelRule}.
 *
 * <p>Replaces {@code SteinMod.onBlockModel}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the chunk build threads, several
 * at once; each listener gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.AT,
        capabilities = Capability.REPLACE,
        chain = Chain.CHAIN,
        thread = EventThread.CHUNK_BUILD)
public final class BlockModelSelect extends Event {

    static final Point<BlockModelSelect> POINT =
            new Point<>(
                    BlockModelSelect.class,
                    BlockModelSelect::new,
                    0,
                    Profiler.Phase.HOOKS.ordinal());

    IBlockAccess world;
    IBlockState state;
    BlockPos pos;
    IBakedModel model;
    boolean hidden;

    BlockModelSelect() {}

    void set(IBlockAccess world, IBlockState state, BlockPos pos, IBakedModel model) {
        this.world = world;
        this.state = state;
        this.pos = pos;
        this.model = model;
        this.hidden = false;
    }

    @Override
    void clear() {
        this.world = null;
        this.state = null;
        this.pos = null;
        this.model = null;
    }

    /** Returns the chunk's view of the world. */
    public IBlockAccess world() {
        return world;
    }

    /** Returns the block. */
    public IBlockState state() {
        return state;
    }

    /** Returns where. */
    public BlockPos pos() {
        return pos;
    }

    /** Returns the model to build it with. */
    public IBakedModel model() {
        return model;
    }

    /** Sets the model to build it with. */
    public void model(IBakedModel model) {
        this.model = model;
    }

    /** Leaves the block out of the chunk's mesh: it is not drawn at all. */
    public void hide() {
        hidden = true;
    }

    /** Whether a listener left the block out. */
    public boolean isHidden() {
        return hidden;
    }
}
