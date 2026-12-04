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
 * One of the game's HUD elements is drawn, with its current box: where the Stein HUD grid placed it
 * (moved, scaled) or, for an element the grid leaves to the game, the game's own place. Health,
 * armor, hunger and air are drawn by one call of the game and are one element, {@link
 * Element#STATUS}. Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class HudElementDraw {

    private HudElementDraw() {}

    /**
     * Before the element. Cancelled, it is not drawn this frame (draw your own in its box).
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

        static final Point<HudElementDraw.Pre> POINT =
                new Point<>(
                        HudElementDraw.Pre.class,
                        HudElementDraw.Pre::new,
                        Point.OWNED | Point.DRAWS,
                        Profiler.Phase.HUD.ordinal());

        HudElementDraw.Element element;
        int x;
        int y;
        int width;
        int height;
        float partialTicks;

        Pre() {}

        void set(
                HudElementDraw.Element element,
                int x,
                int y,
                int width,
                int height,
                float partialTicks) {
            this.element = element;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.partialTicks = partialTicks;
        }

        @Override
        void clear() {
            this.element = null;
        }

        /** Returns which element. */
        public HudElementDraw.Element element() {
            return element;
        }

        /** Returns the box's left, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the box's top. */
        public int y() {
            return y;
        }

        /** Returns the box's width. */
        public int width() {
            return width;
        }

        /** Returns the box's height. */
        public int height() {
            return height;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }

    /**
     * After the element: draw over it.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, capabilities = Capability.DRAW, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<HudElementDraw.Post> POINT =
                new Point<>(
                        HudElementDraw.Post.class,
                        HudElementDraw.Post::new,
                        Point.OWNED | Point.DRAWS,
                        Profiler.Phase.HUD.ordinal());

        HudElementDraw.Element element;
        int x;
        int y;
        int width;
        int height;
        float partialTicks;

        Post() {}

        void set(
                HudElementDraw.Element element,
                int x,
                int y,
                int width,
                int height,
                float partialTicks) {
            this.element = element;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.partialTicks = partialTicks;
        }

        @Override
        void clear() {
            this.element = null;
        }

        /** Returns which element. */
        public HudElementDraw.Element element() {
            return element;
        }

        /** Returns the box's left, in GUI pixels. */
        public int x() {
            return x;
        }

        /** Returns the box's top. */
        public int y() {
            return y;
        }

        /** Returns the box's width. */
        public int width() {
            return width;
        }

        /** Returns the box's height. */
        public int height() {
            return height;
        }

        /** Returns the fraction of the tick. */
        public float partialTicks() {
            return partialTicks;
        }
    }

    /** The game's HUD elements. */
    public enum Element {
        /** The crosshair. */
        CROSSHAIR,
        /** The hotbar with its items. */
        HOTBAR,
        /** Health, armor, hunger and air (and the mount's health): one call of the game. */
        STATUS,
        /** The experience bar and level. */
        EXPERIENCE,
        /** The horse's jump bar (in place of the experience bar while riding). */
        JUMP_BAR,
        /** The held item's name above the hotbar, after switching. */
        ITEM_NAME,
        /** The boss bar. */
        BOSS,
        /** The sidebar scoreboard. */
        SCOREBOARD,
        /** The action bar text (only when the Stein HUD grid draws it). */
        ACTION_BAR,
        /** The chat. */
        CHAT,
        /** The Tab list. */
        PLAYER_LIST,
        /** The pumpkin overlay. */
        PUMPKIN,
        /** The nether portal overlay. */
        PORTAL,
        /** The F3 screen. */
        DEBUG
    }
}
