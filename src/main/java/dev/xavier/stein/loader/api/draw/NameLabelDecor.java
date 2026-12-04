/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;

import net.minecraft.entity.Entity;

/**
 * One entity's name label, beyond the text the game gives it: its own {@link NameLabelStyle}, a
 * text before and after the name (a symbol, a rank, a health number) and a second line above it.
 *
 * <p>Asked once per entity per frame, together with its {@link EntityAppearance}, and drawn by the
 * same cached path as every label: a label whose parts did not change since the last frame costs
 * what a plain label costs. <b>Hand out the same String objects</b> (or equal ones) while nothing
 * changed; a new text is measured and uploaded once.
 *
 * <pre>
 * NameLabelDecor.register((entity, out) -&gt; {
 *     if (isAlly(entity)) {
 *         out.style(ALLY).before(ALLY_MARK).secondLine(HEALTH_TEXT[health(entity)]);
 *     }
 * });
 * </pre>
 *
 * <p>Who gets a label and from how far stays the game's rule; the label's text is the game's name
 * (after the older name hooks). The sneaking label is a single faint line: it keeps the style and
 * the texts before and after, without the second line. Providers run in priority order, lower
 * first; the last one to set a field wins. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class NameLabelDecor {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Describes an entity's label; called once per entity per frame. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per entity per frame, with its look.
         *
         * @param entity the entity whose label may be drawn this frame
         * @param out its label so far (nothing added, then the earlier providers'); change what you
         *     want
         */
        void decorate(Entity entity, NameLabelDecor out);
    }

    private NameLabelStyle style;
    private String before;
    private String after;
    private String secondLine;

    /** For the Loader: one is reused for every entity. */
    public NameLabelDecor() {}

    /**
     * Registers a provider with {@link #DEFAULT_PRIORITY}.
     *
     * @param provider called once per entity per frame
     * @return the handle that removes it
     */
    public static Registration register(Provider provider) {
        return register(DEFAULT_PRIORITY, provider);
    }

    /**
     * Registers a provider.
     *
     * @param priority lower runs first; a later provider can override what an earlier one set
     * @param provider called once per entity per frame
     * @return the handle that removes it
     */
    public static Registration register(int priority, Provider provider) {
        return DrawHost.INSTANCE.nameLabelDecor(priority, provider);
    }

    /** Back to the plain label (the Loader calls it before the providers). */
    public void reset() {
        style = null;
        before = null;
        after = null;
        secondLine = null;
    }

    /** The style so far; null = the global style. */
    public NameLabelStyle style() {
        return style;
    }

    /**
     * This entity's label style.
     *
     * @param style the style (keep it in a field); null = the global style
     * @return this
     */
    public NameLabelDecor style(NameLabelStyle style) {
        this.style = style;
        return this;
    }

    /** The text before the name so far, or null. */
    public String before() {
        return before;
    }

    /**
     * A text before the name, with its own formatting codes (the name's own codes start fresh after
     * it).
     *
     * @param text a symbol or short text; null removes it
     * @return this
     */
    public NameLabelDecor before(String text) {
        before = text;
        return this;
    }

    /** The text after the name so far, or null. */
    public String after() {
        return after;
    }

    /**
     * A text after the name, with its own formatting codes.
     *
     * @param text a symbol or short text; null removes it
     * @return this
     */
    public NameLabelDecor after(String text) {
        after = text;
        return this;
    }

    /** The second line so far, or null. */
    public String secondLine() {
        return secondLine;
    }

    /**
     * A second line above the name, in the same style (with formatting codes).
     *
     * @param text the line; null removes it
     * @return this
     */
    public NameLabelDecor secondLine(String text) {
        secondLine = text;
        return this;
    }
}
