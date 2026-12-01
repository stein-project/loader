/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;

/**
 * A name label look: the background, the text, the size and the height. Immutable: each {@code
 * with} method returns a copy with one thing changed, starting from {@link #VANILLA}.
 *
 * <p>Given to entities by a {@link NameLabelDecor} provider ({@link NameLabelDecor#style}); a mod
 * that restyles every label hands the same style to every entity. The renderer keeps what it builds
 * per style (backgrounds, text runs, templates), so <b>keep your styles in fields and hand out the
 * same objects</b>: a new object every frame is a new style every frame. Up to 15 different styles
 * can be on screen at once; a style no label used for a second gives its place to a new one, and
 * past that the extra ones are drawn with the game's look.
 *
 * <pre>
 * static final NameLabelStyle ALLY = NameLabelStyle.VANILLA
 *         .withBackground(true, 0x6000A000)
 *         .withCornerRadius(3);
 * </pre>
 */
@Experimental(since = "0.2.0")
public final class NameLabelStyle {

    /** The game's background: black at 25% (alpha 63). */
    public static final int VANILLA_BACKGROUND = 0x3F000000;

    /** The game's look. */
    public static final NameLabelStyle VANILLA =
            new NameLabelStyle(
                    true, VANILLA_BACKGROUND, 0, 0, 0, false, 0xFFFFFF, false, 1.0F, 0.0F);

    /** The largest corner radius, in label pixels (the game's label is 9 pixels high). */
    public static final int MAX_CORNER_RADIUS = 6;

    /** The largest padding, in label pixels, on each side. */
    public static final int MAX_PADDING = 8;

    /** A background behind the text (false: the text alone). */
    public final boolean background;

    /** The background's color, ARGB (alpha in the top byte). */
    public final int backgroundColor;

    /** Label pixels added left and right of the game's background. */
    public final int paddingX;

    /** Label pixels added above and below the game's background. */
    public final int paddingY;

    /** The background's corner radius in label pixels; 0 = square, as the game. */
    public final int cornerRadius;

    /** The game's drop shadow under the text (not on a sneaking player's faint label). */
    public final boolean textShadow;

    /** The text's color, RGB, where no formatting code gives one (the game's is white). */
    public final int textColor;

    /** Leaves the formatting codes out: the whole name in {@link #textColor}, ranks ignored. */
    public final boolean plainText;

    /** The label's size; 1 = the game's. Between 0.1 and 4. */
    public final float scale;

    /** How far above the game's height, in blocks (negative goes down). Between -4 and 4. */
    public final float heightOffset;

    private NameLabelStyle(
            boolean background,
            int backgroundColor,
            int paddingX,
            int paddingY,
            int cornerRadius,
            boolean textShadow,
            int textColor,
            boolean plainText,
            float scale,
            float heightOffset) {
        this.background = background;
        this.backgroundColor = backgroundColor;
        this.paddingX = Math.max(0, Math.min(MAX_PADDING, paddingX));
        this.paddingY = Math.max(0, Math.min(MAX_PADDING, paddingY));
        this.cornerRadius = Math.max(0, Math.min(MAX_CORNER_RADIUS, cornerRadius));
        this.textShadow = textShadow;
        this.textColor = textColor & 0xFFFFFF;
        this.plainText = plainText;
        this.scale = Float.isFinite(scale) ? Math.max(0.1F, Math.min(4.0F, scale)) : 1.0F;
        this.heightOffset =
                Float.isFinite(heightOffset) ? Math.max(-4.0F, Math.min(4.0F, heightOffset)) : 0.0F;
    }

    /**
     * The background.
     *
     * @param on false draws the text alone
     * @param argb its color, alpha in the top byte ({@link #VANILLA_BACKGROUND} is the game's)
     * @return a copy with the background changed
     */
    public NameLabelStyle withBackground(boolean on, int argb) {
        return new NameLabelStyle(
                on,
                argb,
                paddingX,
                paddingY,
                cornerRadius,
                textShadow,
                textColor,
                plainText,
                scale,
                heightOffset);
    }

    /**
     * Room around the text, on top of the game's.
     *
     * @param x label pixels left and right, 0 to {@link #MAX_PADDING}
     * @param y label pixels above and below, 0 to {@link #MAX_PADDING}
     * @return a copy with the padding changed
     */
    public NameLabelStyle withPadding(int x, int y) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                x,
                y,
                cornerRadius,
                textShadow,
                textColor,
                plainText,
                scale,
                heightOffset);
    }

    /**
     * Rounded corners.
     *
     * @param radius label pixels, 0 (square) to {@link #MAX_CORNER_RADIUS}
     * @return a copy with the corners changed
     */
    public NameLabelStyle withCornerRadius(int radius) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                paddingX,
                paddingY,
                radius,
                textShadow,
                textColor,
                plainText,
                scale,
                heightOffset);
    }

    /**
     * The text's drop shadow.
     *
     * @param on true for the shadow
     * @return a copy with the shadow changed
     */
    public NameLabelStyle withShadow(boolean on) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                paddingX,
                paddingY,
                cornerRadius,
                on,
                textColor,
                plainText,
                scale,
                heightOffset);
    }

    /**
     * The text's color.
     *
     * @param rgb the color where no formatting code gives one (0xFFFFFF is the game's)
     * @param plain true leaves the formatting codes out, so the whole name is {@code rgb}
     * @return a copy with the text color changed
     */
    public NameLabelStyle withTextColor(int rgb, boolean plain) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                paddingX,
                paddingY,
                cornerRadius,
                textShadow,
                rgb,
                plain,
                scale,
                heightOffset);
    }

    /**
     * The label's size.
     *
     * @param scale 1 is the game's, 0.1 to 4
     * @return a copy with the size changed
     */
    public NameLabelStyle withScale(float scale) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                paddingX,
                paddingY,
                cornerRadius,
                textShadow,
                textColor,
                plainText,
                scale,
                heightOffset);
    }

    /**
     * The label's height above the head.
     *
     * @param blocks added to the game's height, -4 to 4 (negative goes down)
     * @return a copy with the height changed
     */
    public NameLabelStyle withHeightOffset(float blocks) {
        return new NameLabelStyle(
                background,
                backgroundColor,
                paddingX,
                paddingY,
                cornerRadius,
                textShadow,
                textColor,
                plainText,
                scale,
                blocks);
    }
}
