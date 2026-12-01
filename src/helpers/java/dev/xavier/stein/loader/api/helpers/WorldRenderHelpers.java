/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.WorldRender;

/**
 * Small conveniences over {@link WorldRender}: an entity's hit box, filled or outlined, where it is
 * drawn this frame.
 *
 * <p>Built only on the public API ({@link WorldRender#entityBounds}, {@link WorldRender#box},
 * {@link WorldRender#boxOutline}). Call where WorldRender draws (a {@code WorldDraw} layer), on the
 * game thread.
 */
@Experimental(since = "0.2.0")
public final class WorldRenderHelpers {

    private static final double[] BOX = new double[6];

    private WorldRenderHelpers() {}

    /**
     * An entity's hit box, filled.
     *
     * @param entity the entity (Entity)
     * @param argb the color
     */
    public static void entityBox(Object entity, int argb) {
        if (WorldRender.entityBounds(entity, BOX)) {
            WorldRender.box(BOX[0], BOX[1], BOX[2], BOX[3], BOX[4], BOX[5], argb);
        }
    }

    /**
     * The edges of an entity's hit box.
     *
     * @param entity the entity (Entity)
     * @param width the line width, in blocks
     * @param argb the color
     */
    public static void entityOutline(Object entity, double width, int argb) {
        if (WorldRender.entityBounds(entity, BOX)) {
            WorldRender.boxOutline(BOX[0], BOX[1], BOX[2], BOX[3], BOX[4], BOX[5], width, argb);
        }
    }
}
