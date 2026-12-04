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

/**
 * A button on a screen was clicked (GuiScreen.actionPerformed). Listen to {@link Pre} or {@link
 * Post}.
 */
@Experimental(since = "0.2.0")
public final class ScreenAction {

    private ScreenAction() {}

    /**
     * Before the screen acts. Cancelled (a button the mod added, a click it handles), the screen
     * does not see it.
     *
     * <p>Replaces {@code SteinMod.onGuiAction}.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
     * cancels ends it: the ones after it do not hear it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, capabilities = Capability.CANCEL, chain = Chain.FIRST_WINS)
    public static final class Pre extends CancellableEvent {

        static final Point<ScreenAction.Pre> POINT =
                new Point<>(
                        ScreenAction.Pre.class,
                        ScreenAction.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

        GuiScreen screen;
        GuiButton button;

        Pre() {}

        void set(GuiScreen screen, GuiButton button) {
            this.screen = screen;
            this.button = button;
        }

        @Override
        void clear() {
            this.screen = null;
            this.button = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the button. */
        public GuiButton button() {
            return button;
        }
    }

    /**
     * After the screen acted on the click.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenAction.Post> POINT =
                new Point<>(
                        ScreenAction.Post.class,
                        ScreenAction.Post::new,
                        Point.OWNED,
                        Profiler.Phase.EVENTS.ordinal());

        GuiScreen screen;
        GuiButton button;

        Post() {}

        void set(GuiScreen screen, GuiButton button) {
            this.screen = screen;
            this.button = button;
        }

        @Override
        void clear() {
            this.screen = null;
            this.button = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the button. */
        public GuiButton button() {
            return button;
        }
    }
}
