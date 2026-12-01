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
 * A mouse event of the game's input loop (Minecraft.runTick), with its data. Screens get their
 * mouse through {@link ScreenMouse}. Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class MouseInput {

    private MouseInput() {}

    /**
     * Before the game sees the event. Cancelled, the game never sees it (no click, no {@link
     * Post}).
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<MouseInput.Pre> POINT =
                new Point<>(
                        MouseInput.Pre.class,
                        MouseInput.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        int button;
        boolean down;
        int wheel;
        int x;
        int y;

        Pre() {}

        void set(int button, boolean down, int wheel, int x, int y) {
            this.button = button;
            this.down = down;
            this.wheel = wheel;
            this.x = x;
            this.y = y;
        }

        /** Returns the button (0 left, 1 right, 2 middle), or -1 for a move or a wheel turn. */
        public int button() {
            return button;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns the wheel turn: positive up, negative down, 0 none. */
        public int wheel() {
            return wheel;
        }

        /** Returns the window x in pixels. */
        public int x() {
            return x;
        }

        /** Returns the window y in pixels, from the bottom. */
        public int y() {
            return y;
        }
    }

    /**
     * After the game handled the event.
     *
     * <p>Replaces {@code SteinMod.onMouseInput}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<MouseInput.Post> POINT =
                new Point<>(
                        MouseInput.Post.class,
                        MouseInput.Post::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        int button;
        boolean down;
        int wheel;
        int x;
        int y;

        Post() {}

        void set(int button, boolean down, int wheel, int x, int y) {
            this.button = button;
            this.down = down;
            this.wheel = wheel;
            this.x = x;
            this.y = y;
        }

        /** Returns the button (0 left, 1 right, 2 middle), or -1 for a move or a wheel turn. */
        public int button() {
            return button;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns the wheel turn: positive up, negative down, 0 none. */
        public int wheel() {
            return wheel;
        }

        /** Returns the window x in pixels. */
        public int x() {
            return x;
        }

        /** Returns the window y in pixels, from the bottom. */
        public int y() {
            return y;
        }
    }
}
