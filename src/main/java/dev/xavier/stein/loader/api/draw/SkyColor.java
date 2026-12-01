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
 * The sky's color this frame (the dome above; the horizon follows the {@link FogParams} color).
 * Asked once per frame, with the game's color already in.
 *
 * <pre>
 * SkyColor.register(out -&gt; out.color(0x203060));
 * </pre>
 *
 * <p>A value read by the renderer once per frame: there is no per-draw cost. Providers run in
 * priority order, lower first; the last one to set the color wins. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class SkyColor {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Describes the frame's sky color. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per frame, the first time the sky color is needed.
         *
         * @param out the color so far (the game's, then the earlier providers'); change it if you
         *     want
         */
        void sky(SkyColor out);
    }

    private int color;

    /** For the Loader: one is reused every frame. */
    public SkyColor() {}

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
     * @param priority lower runs first; a later provider can override an earlier one's color
     * @param provider called once per frame
     * @return the handle that removes it
     */
    public static Registration register(int priority, Provider provider) {
        return DrawHost.INSTANCE.skyColor(priority, provider);
    }

    /** The game's color (the Loader, every frame). */
    public void reset(int rgb) {
        color = rgb & 0xFFFFFF;
    }

    /** The sky's color, RGB. */
    public int color() {
        return color;
    }

    /**
     * Sets the color.
     *
     * @param rgb the sky's color
     * @return this
     */
    public SkyColor color(int rgb) {
        color = rgb & 0xFFFFFF;
        return this;
    }
}
