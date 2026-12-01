/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.hooks.EntityLook;
import dev.xavier.stein.bridge.hooks.EntityLooks;
import dev.xavier.stein.bridge.hooks.GameHooks;
import dev.xavier.stein.loader.api.WorldRender;

/**
 * The outlines of {@link EntityLook#outline}: after the entities, a line box around each entity the
 * game drew this frame whose look has an outline color, through the same WorldRender call a mod
 * would use. Only the entities actually drawn (in view, within the entity distance, not hidden),
 * read from the frame's looks without asking the providers again.
 */
final class Outlines {

    /** The line's width, in blocks. */
    private static final double WIDTH = 0.03;

    private static final double[] BOX = new double[6];

    private Outlines() {}

    static void draw() {
        int n = GameHooks.drawnEntityCount();
        for (int i = 0; i < n; i++) {
            Object e = GameHooks.drawnEntity(i);
            EntityLook look = EntityLooks.of(e);
            if (look.outline != 0 && look.visibility != EntityLook.HIDDEN) {
                if (WorldRender.entityBounds(e, BOX)) {
                    WorldRender.boxOutline(
                            BOX[0], BOX[1], BOX[2], BOX[3], BOX[4], BOX[5], WIDTH, look.outline);
                }
            }
        }
    }
}
