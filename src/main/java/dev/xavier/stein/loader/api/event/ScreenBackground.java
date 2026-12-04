/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.gui.GuiScreen;

/**
 * A screen's background (GuiScreen.drawWorldBackground: the dark gradient over the world, the dirt
 * in the menus). Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class ScreenBackground {

    private ScreenBackground() {}

    /**
     * Before the background. Cancelled, it is not drawn (draw your own).
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(
            phase = Phase.PRE,
            capabilities = {Capability.CANCEL, Capability.DRAW},
            chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<ScreenBackground.Pre> POINT =
                new Point<>(
                        ScreenBackground.Pre.class,
                        ScreenBackground.Pre::new,
                        Point.OWNED | Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        GuiScreen screen;

        Pre() {}

        void set(GuiScreen screen) {
            this.screen = screen;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }
    }

    /**
     * After the background, before the screen's content.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenBackground.Post> POINT =
                new Point<>(
                        ScreenBackground.Post.class,
                        ScreenBackground.Post::new,
                        Point.OWNED | Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        GuiScreen screen;

        Post() {}

        void set(GuiScreen screen) {
            this.screen = screen;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }
    }
}
