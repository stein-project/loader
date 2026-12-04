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
 * The terrain fog of this frame: where it starts and ends, and its color. Asked once per frame,
 * with the game's values already in.
 *
 * <pre>
 * FogParams.register(out -&gt; out.start(out.end() * 0.9F));
 * </pre>
 *
 * <p>Only the distance fog of the terrain changes; the fog under water or lava, in the Nether, with
 * blindness and in the clouds stays the game's. The color is also the color the sky fades into at
 * the horizon. A value read by the renderer once per frame: there is no per-draw cost. Providers
 * run in priority order, lower first; the last one to set a field wins. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class FogParams {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Describes the frame's fog. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per frame, when the fog color is computed.
         *
         * @param out the fog so far (the game's, then the earlier providers'); change what you want
         */
        void fog(FogParams out);
    }

    private float start;
    private float end;
    private int color;

    /** For the Loader: one is reused every frame. */
    public FogParams() {}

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
        return DrawHost.INSTANCE.fogParams(priority, provider);
    }

    /** The game's values (the Loader, every frame). */
    public void reset(float start, float end, int color) {
        this.start = start;
        this.end = end;
        this.color = color & 0xFFFFFF;
    }

    /** Where the fog starts, in blocks from the camera. */
    public float start() {
        return start;
    }

    /**
     * Sets where the fog starts.
     *
     * @param blocks where the fog starts
     * @return this
     */
    public FogParams start(float blocks) {
        if (Float.isFinite(blocks)) {
            start = Math.max(0.0F, blocks);
        }
        return this;
    }

    /** Where the fog is complete, in blocks from the camera (the render distance in the game). */
    public float end() {
        return end;
    }

    /**
     * Sets where the fog is complete.
     *
     * @param blocks where the fog is complete (kept beyond the start)
     * @return this
     */
    public FogParams end(float blocks) {
        if (Float.isFinite(blocks)) {
            end = Math.max(0.0F, blocks);
        }
        return this;
    }

    /** The fog's color, RGB. */
    public int color() {
        return color;
    }

    /**
     * Sets the color.
     *
     * @param rgb the fog's color
     * @return this
     */
    public FogParams color(int rgb) {
        color = rgb & 0xFFFFFF;
        return this;
    }
}
