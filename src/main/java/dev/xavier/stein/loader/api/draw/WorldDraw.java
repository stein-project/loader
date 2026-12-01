/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;

/**
 * Drawing into the world at one of its layers, through {@code WorldRender}, {@code Render} and
 * {@code Mesh} (never OpenGL directly: under the Stein renderer the world is recorded and replayed,
 * and Vulkan has no OpenGL at all).
 *
 * <pre>
 * Registration r = WorldDraw.register(WorldDraw.Layer.AFTER_ENTITIES, partialTicks -&gt;
 *         WorldRender.blockOutline(x, y, z, 0.02, 0xFF55FF55));
 * </pre>
 *
 * <p>Each layer is a point of the game's world pass, with the camera matrix (except {@link
 * Layer#HAND}). A layer nobody registered for costs nothing: no recording is opened for it. Drawers
 * of a layer run in priority order, lower first (drawn first, so a later one draws on top). Game
 * thread only.
 */
@Experimental(since = "0.2.0")
public final class WorldDraw {

    /** The priority of {@link #register(Layer, Drawer)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Where in the world pass. */
    @Experimental(since = "0.2.0")
    public enum Layer {
        /** After the sky (sun, moon, stars), before the terrain: behind everything. */
        AFTER_SKY,
        /** After the opaque terrain (solid and cutout blocks), before the entities. */
        AFTER_OPAQUE,
        /** After the entities and block entities, before particles, weather and water. */
        AFTER_ENTITIES,
        /** After the translucent terrain (water, stained glass): the older onRenderWorld point. */
        AFTER_TRANSLUCENT,
        /** After the high clouds, last in the world, before the hand. */
        LAST,
        /**
         * After the first-person hand, with the hand's projection and the eye at the origin: on top
         * of the world, below the HUD.
         */
        HAND
    }

    /** Draws at a layer, every frame. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Drawer {

        /**
         * Called every frame at the layer, inside the layer's recording.
         *
         * @param partialTicks fraction of the current tick, for interpolated positions
         */
        void draw(float partialTicks);
    }

    private WorldDraw() {}

    /**
     * Registers a drawer with {@link #DEFAULT_PRIORITY}.
     *
     * @param layer where in the world pass
     * @param drawer called every frame at that point
     * @return the handle that removes it
     */
    public static Registration register(Layer layer, Drawer drawer) {
        return register(layer, DEFAULT_PRIORITY, drawer);
    }

    /**
     * Registers a drawer.
     *
     * @param layer where in the world pass
     * @param priority lower draws first (under a later one)
     * @param drawer called every frame at that point
     * @return the handle that removes it
     */
    public static Registration register(Layer layer, int priority, Drawer drawer) {
        return DrawHost.INSTANCE.worldDraw(layer, priority, drawer);
    }
}
