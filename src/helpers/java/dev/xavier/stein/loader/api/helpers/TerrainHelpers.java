/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Terrain;

import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

/**
 * Searches over the loaded world, next to {@link Terrain}.
 *
 * <p>Built only on the game's own classes. Game thread.
 */
@Experimental(since = "0.2.0")
public final class TerrainHelpers {

    /** Receives each position of a search. */
    @FunctionalInterface
    public interface Visitor {
        /**
         * One position found.
         *
         * @param x block x
         * @param y block y
         * @param z block z
         */
        void at(int x, int y, int z);
    }

    private TerrainHelpers() {}

    /**
     * Every loaded monster cage (spawner).
     *
     * @param visitor gets each one's position
     */
    public static void forEachSpawner(Visitor visitor) {
        World w = Minecraft.getMinecraft().theWorld;
        if (w == null) {
            return;
        }
        for (TileEntity t : w.loadedTileEntityList) {
            if (t instanceof TileEntityMobSpawner) {
                BlockPos p = t.getPos();
                visitor.at(p.getX(), p.getY(), p.getZ());
            }
        }
    }
}
