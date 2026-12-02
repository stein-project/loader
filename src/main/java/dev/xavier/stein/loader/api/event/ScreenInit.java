/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.List;

/**
 * A screen is being built (initGui, from GuiScreen.setWorldAndResolution): when it opens and
 * whenever the window is resized. Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class ScreenInit {

    private ScreenInit() {}

    /**
     * Before initGui: the screen's size is set; its buttons are about to be rebuilt.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, chain = Chain.ALL)
    public static final class Pre extends Event {

        static final Point<ScreenInit.Pre> POINT =
                new Point<>(
                        ScreenInit.Pre.class,
                        ScreenInit.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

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
     * After initGui: add buttons of your own.
     *
     * <p>Replaces {@code SteinMod.onGuiInit}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.MODIFY, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenInit.Post> POINT =
                new Point<>(
                        ScreenInit.Post.class,
                        ScreenInit.Post::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

        GuiScreen screen;
        List<GuiButton> buttons;

        Post() {}

        void set(GuiScreen screen, List<GuiButton> buttons) {
            this.screen = screen;
            this.buttons = buttons;
        }

        @Override
        void clear() {
            this.screen = null;
            this.buttons = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /**
         * Returns the screen's button list: add or remove buttons (ScreenAction gets their clicks).
         */
        public List<GuiButton> buttons() {
            return buttons;
        }
    }
}
