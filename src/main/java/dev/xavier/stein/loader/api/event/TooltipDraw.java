/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.item.ItemStack;

import java.util.List;

/**
 * A tooltip is drawn on a screen: an item's (GuiScreen.renderToolTip, with its stack) or a text one
 * (a chat component's hover text, a tab's or button's name in a container screen). Listen to {@link
 * Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class TooltipDraw {

    private TooltipDraw() {}

    /**
     * Before the tooltip. Cancelled, it is not drawn (draw your own).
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

        static final Point<TooltipDraw.Pre> POINT =
                new Point<>(
                        TooltipDraw.Pre.class,
                        TooltipDraw.Pre::new,
                        Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        ItemStack stack;
        List<String> lines;
        int x;
        int y;

        Pre() {}

        void set(ItemStack stack, List<String> lines, int x, int y) {
            this.stack = stack;
            this.lines = lines;
            this.x = x;
            this.y = y;
        }

        @Override
        void clear() {
            this.stack = null;
            this.lines = null;
        }

        /** Returns the item, or null for a text tooltip. */
        public ItemStack stack() {
            return stack;
        }

        /** Returns the lines about to be drawn. */
        public List<String> lines() {
            return lines;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int y() {
            return y;
        }
    }

    /**
     * After the tooltip was drawn.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<TooltipDraw.Post> POINT =
                new Point<>(
                        TooltipDraw.Post.class,
                        TooltipDraw.Post::new,
                        Point.DRAWS,
                        Profiler.Phase.SCREEN.ordinal());

        ItemStack stack;
        List<String> lines;
        int x;
        int y;

        Post() {}

        void set(ItemStack stack, List<String> lines, int x, int y) {
            this.stack = stack;
            this.lines = lines;
            this.x = x;
            this.y = y;
        }

        @Override
        void clear() {
            this.stack = null;
            this.lines = null;
        }

        /** Returns the item, or null for a text tooltip. */
        public ItemStack stack() {
            return stack;
        }

        /** Returns the lines drawn. */
        public List<String> lines() {
            return lines;
        }

        /** Returns the mouse x, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the mouse y, in GUI pixels. */
        public int y() {
            return y;
        }
    }
}
