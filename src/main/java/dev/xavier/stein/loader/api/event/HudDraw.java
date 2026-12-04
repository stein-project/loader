/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

/**
 * Drawing on the HUD, every frame while playing (also under a screen, as the game draws its HUD
 * there). Each listener draws in a render session of its own; its time counts for its mod in F3.
 * Listen to {@link UnderGrid} or {@link Top}.
 */
@Experimental(since = "0.2.0")
public final class HudDraw {

    private HudDraw() {}

    /**
     * After the game's HUD, before the Stein HUD grid's elements.
     *
     * <p>Replaces {@code SteinMod.onOverlay}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class UnderGrid extends Event {

        static final Point<HudDraw.UnderGrid> POINT =
                new Point<>(
                        HudDraw.UnderGrid.class,
                        HudDraw.UnderGrid::new,
                        Point.OWNED | Point.TIMED | Point.SESSION | Point.DRAWS,
                        Profiler.Phase.HUD.ordinal());

        float partialTicks;

        UnderGrid() {}

        void set(float partialTicks) {
            this.partialTicks = partialTicks;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }

    /**
     * Over everything, the grid's elements included (the depth is cleared first).
     *
     * <p>Replaces {@code SteinMod.onOverlayTop}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class Top extends Event {

        static final Point<HudDraw.Top> POINT =
                new Point<>(
                        HudDraw.Top.class,
                        HudDraw.Top::new,
                        Point.OWNED | Point.TIMED | Point.SESSION | Point.DRAWS,
                        Profiler.Phase.HUD.ordinal());

        float partialTicks;

        Top() {}

        void set(float partialTicks) {
            this.partialTicks = partialTicks;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }
}
