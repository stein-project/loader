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
 * A keyboard event of the game's input loop (Minecraft.runTick), with its key. Screens get their
 * keys through {@link ScreenKey}. Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class KeyInput {

    private KeyInput() {}

    /**
     * Before the game sees the key. Cancelled, the game never sees it (no key binding reacts, no
     * {@link Post}).
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<KeyInput.Pre> POINT =
                new Point<>(
                        KeyInput.Pre.class,
                        KeyInput.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        int key;
        char character;
        boolean down;
        boolean repeat;

        Pre() {}

        void set(int key, char character, boolean down, boolean repeat) {
            this.key = key;
            this.character = character;
            this.down = down;
            this.repeat = repeat;
        }

        /** Returns the LWJGL key code (org.lwjgl.input.Keyboard.KEY_*). */
        public int key() {
            return key;
        }

        /** Returns the typed character, or 0. */
        public char character() {
            return character;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns a repeat of a held key. */
        public boolean repeat() {
            return repeat;
        }
    }

    /**
     * After the game handled the key: key bindings already reflect it.
     *
     * <p>Replaces {@code SteinMod.onKeyInput}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<KeyInput.Post> POINT =
                new Point<>(
                        KeyInput.Post.class,
                        KeyInput.Post::new,
                        Point.OWNED,
                        Profiler.Phase.INPUT.ordinal());

        int key;
        char character;
        boolean down;
        boolean repeat;

        Post() {}

        void set(int key, char character, boolean down, boolean repeat) {
            this.key = key;
            this.character = character;
            this.down = down;
            this.repeat = repeat;
        }

        /** Returns the LWJGL key code (org.lwjgl.input.Keyboard.KEY_*). */
        public int key() {
            return key;
        }

        /** Returns the typed character, or 0. */
        public char character() {
            return character;
        }

        /** Returns pressed (true) or released. */
        public boolean down() {
            return down;
        }

        /** Returns a repeat of a held key. */
        public boolean repeat() {
            return repeat;
        }
    }
}
