/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Lang;

/**
 * Color arithmetic (ARGB ints) and the game's sixteen formatting colors ("§0" to "§f"), as the
 * options of a mod store them: by their code.
 *
 * <p>Built only on the public API ({@link Lang} for the color names). Any thread.
 */
@Experimental(since = "0.2.0")
public final class Colors {

    /** Game color codes (0-9, a-f). */
    public static final String CODES = "0123456789abcdef";

    /** Color of each code, without alpha. */
    private static final int[] RGB = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    };

    private Colors() {}

    /**
     * The color with the alpha multiplied by a.
     *
     * @param argb the color
     * @param a 0 to 1
     * @return the color with the new alpha
     */
    public static int alpha(int argb, float a) {
        int al = Math.round((argb >>> 24) * clamp01(a));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    /**
     * The blend of two colors, alpha included.
     *
     * @param from the color at 0
     * @param to the color at 1
     * @param t 0 to 1
     * @return the blend
     */
    public static int mix(int from, int to, float t) {
        float u = clamp01(t);
        int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * u);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * u);
        int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * u);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * u);
        return a << 24 | r << 16 | g << 8 | b;
    }

    /**
     * Index (0-15) of a color code ("f", "c"...); unknown = white.
     *
     * @param code a color code
     * @return the index
     */
    public static int colorIndex(String code) {
        int i =
                code == null || code.isEmpty()
                        ? -1
                        : CODES.indexOf(Character.toLowerCase(code.charAt(0)));
        return i < 0 ? CODES.length() - 1 : i;
    }

    /**
     * The color (RGB, no alpha) of a color code; unknown codes are white.
     *
     * @param code a color code ("f", "c"...)
     * @return the color, 0xRRGGBB
     */
    public static int rgb(String code) {
        return RGB[colorIndex(code)];
    }

    /**
     * The color (RGB, no alpha) of a color index.
     *
     * @param index 0 to 15 ({@link #colorIndex})
     * @return the color, 0xRRGGBB
     */
    public static int rgb(int index) {
        return RGB[Math.max(0, Math.min(RGB.length - 1, index))];
    }

    /**
     * Formatting prefix (section sign + code) for a colored string.
     *
     * @param code a color code
     * @return "§" and the code
     */
    public static String fmt(String code) {
        return "§" + CODES.charAt(colorIndex(code));
    }

    /**
     * Name of the color, in the game's language.
     *
     * @param code a color code
     * @return the translated name
     */
    public static String colorName(String code) {
        return Lang.tr("steinloader.color." + CODES.charAt(colorIndex(code)));
    }

    private static float clamp01(float x) {
        return Math.max(0, Math.min(1, x));
    }
}
