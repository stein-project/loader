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
 * A mouse event on an open screen (GuiScreen.handleMouseInput). Listen to {@link Pre} or {@link
 * Post}.
 */
@Experimental(since = "0.2.0")
public final class ScreenMouse {

    private ScreenMouse() {}

    /**
     * Before the screen gets the event. Cancelled, the screen does not.
     *
     * <p>Replaces {@code SteinMod.onGuiMouseInput}.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<ScreenMouse.Pre> POINT =
                new Point<>(
                        ScreenMouse.Pre.class,
                        ScreenMouse.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        GuiScreen screen;
        int button;
        boolean down;
        int x;
        int y;
        int wheel;

        Pre() {}

        void set(GuiScreen screen, int button, boolean down, int x, int y, int wheel) {
            this.screen = screen;
            this.button = button;
            this.down = down;
            this.x = x;
            this.y = y;
            this.wheel = wheel;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the button, or -1 for a move or a wheel turn. */
        public int button() {
            return button;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int y() {
            return y;
        }

        /** Returns the wheel turn, or 0. */
        public int wheel() {
            return wheel;
        }
    }

    /**
     * After the screen handled the event.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenMouse.Post> POINT =
                new Point<>(
                        ScreenMouse.Post.class,
                        ScreenMouse.Post::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        GuiScreen screen;
        int button;
        boolean down;
        int x;
        int y;
        int wheel;

        Post() {}

        void set(GuiScreen screen, int button, boolean down, int x, int y, int wheel) {
            this.screen = screen;
            this.button = button;
            this.down = down;
            this.x = x;
            this.y = y;
            this.wheel = wheel;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the button, or -1 for a move or a wheel turn. */
        public int button() {
            return button;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int y() {
            return y;
        }

        /** Returns the wheel turn, or 0. */
        public int wheel() {
            return wheel;
        }
    }
}
