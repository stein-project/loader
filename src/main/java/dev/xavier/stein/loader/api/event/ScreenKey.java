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

/** A key typed on an open screen (GuiScreen.keyTyped). Listen to {@link Pre} or {@link Post}. */
@Experimental(since = "0.2.0")
public final class ScreenKey {

    private ScreenKey() {}

    /**
     * Before the screen gets the key. Cancelled, the screen does not.
     *
     * <p>Replaces {@code SteinMod.onGuiKey}.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<ScreenKey.Pre> POINT =
                new Point<>(
                        ScreenKey.Pre.class,
                        ScreenKey.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        GuiScreen screen;
        char character;
        int key;

        Pre() {}

        void set(GuiScreen screen, char character, int key) {
            this.screen = screen;
            this.character = character;
            this.key = key;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the typed character, or 0. */
        public char character() {
            return character;
        }

        /** Returns the LWJGL key code. */
        public int key() {
            return key;
        }
    }

    /**
     * After the screen handled the key.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenKey.Post> POINT =
                new Point<>(
                        ScreenKey.Post.class,
                        ScreenKey.Post::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        GuiScreen screen;
        char character;
        int key;

        Post() {}

        void set(GuiScreen screen, char character, int key) {
            this.screen = screen;
            this.character = character;
            this.key = key;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the typed character, or 0. */
        public char character() {
            return character;
        }

        /** Returns the LWJGL key code. */
        public int key() {
            return key;
        }
    }
}
