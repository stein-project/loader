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

/** The open screen draws itself, every frame. Listen to {@link Pre} or {@link Post}. */
@Experimental(since = "0.2.0")
public final class ScreenDraw {

    private ScreenDraw() {}

    /**
     * Before the screen draws: draw under it, or cancel to leave the screen undrawn this frame
     * (draw your own instead).
     *
     * <p>Replaces {@code SteinMod.beforeDrawScreen}.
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

        static final Point<ScreenDraw.Pre> POINT =
                new Point<>(
                        ScreenDraw.Pre.class,
                        ScreenDraw.Pre::new,
                        Point.OWNED | Point.TIMED | Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        GuiScreen screen;
        int mouseX;
        int mouseY;
        float partialTicks;

        Pre() {}

        void set(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
            this.screen = screen;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
            this.partialTicks = partialTicks;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int mouseX() {
            return mouseX;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int mouseY() {
            return mouseY;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }

    /**
     * After the screen drew: draw over it.
     *
     * <p>Replaces {@code SteinMod.afterDrawScreen}.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<ScreenDraw.Post> POINT =
                new Point<>(
                        ScreenDraw.Post.class,
                        ScreenDraw.Post::new,
                        Point.OWNED | Point.TIMED | Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        GuiScreen screen;
        int mouseX;
        int mouseY;
        float partialTicks;

        Post() {}

        void set(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
            this.screen = screen;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
            this.partialTicks = partialTicks;
        }

        @Override
        void clear() {
            this.screen = null;
        }

        /** Returns the screen. */
        public GuiScreen screen() {
            return screen;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int mouseX() {
            return mouseX;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int mouseY() {
            return mouseY;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }
}
