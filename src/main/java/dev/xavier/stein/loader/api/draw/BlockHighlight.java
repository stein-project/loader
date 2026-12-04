/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;

/**
 * The outline of the block under the crosshair this frame: shown or not, its color and its line
 * width. Asked once per frame, with the game's values already in (black at 40%, 2 pixels).
 *
 * <pre>
 * BlockHighlight.register(out -&gt; out.color(0xC0FFFFFF).width(3));
 * </pre>
 *
 * <p>The box itself (which block, its shape) stays the game's; a mod that wants another shape hides
 * this one and draws its own with {@link WorldDraw}. Providers run in priority order, lower first;
 * the last one to set a field wins. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class BlockHighlight {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** The game's color: black at 40%. */
    public static final int GAME_COLOR = 0x66000000;

    /** The game's line width, in pixels. */
    public static final float GAME_WIDTH = 2.0F;

    /** Describes the frame's block highlight. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per frame, the first time the highlight is needed.
         *
         * @param out the highlight so far (the game's, then the earlier providers'); change what
         *     you want
         */
        void highlight(BlockHighlight out);
    }

    private boolean shown = true;
    private int color = GAME_COLOR;
    private float width = GAME_WIDTH;

    /** For the Loader: one is reused every frame. */
    public BlockHighlight() {}

    /**
     * Registers a provider with {@link #DEFAULT_PRIORITY}.
     *
     * @param provider called once per frame
     * @return the handle that removes it
     */
    public static Registration register(Provider provider) {
        return register(DEFAULT_PRIORITY, provider);
    }

    /**
     * Registers a provider.
     *
     * @param priority lower runs first; a later provider can override what an earlier one set
     * @param provider called once per frame
     * @return the handle that removes it
     */
    public static Registration register(int priority, Provider provider) {
        return DrawHost.INSTANCE.blockHighlight(priority, provider);
    }

    /** The game's values (the Loader, every frame). */
    public void reset() {
        shown = true;
        color = GAME_COLOR;
        width = GAME_WIDTH;
    }

    /** Whether the outline is drawn. */
    public boolean shown() {
        return shown;
    }

    /**
     * Shows or hides the outline.
     *
     * @param shown false leaves the outline out
     * @return this
     */
    public BlockHighlight shown(boolean shown) {
        this.shown = shown;
        return this;
    }

    /** The line's color, ARGB. */
    public int color() {
        return color;
    }

    /**
     * Sets the color.
     *
     * @param argb the line's color, alpha in the top byte
     * @return this
     */
    public BlockHighlight color(int argb) {
        color = argb;
        return this;
    }

    /** The line's width, in pixels. */
    public float width() {
        return width;
    }

    /**
     * Sets the line width.
     *
     * @param pixels the line's width, 0.5 to 10
     * @return this
     */
    public BlockHighlight width(float pixels) {
        if (Float.isFinite(pixels)) {
            width = Math.max(0.5F, Math.min(10.0F, pixels));
        }
        return this;
    }
}
