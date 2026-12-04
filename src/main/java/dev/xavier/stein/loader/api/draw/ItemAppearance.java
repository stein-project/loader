/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;

/**
 * How an item stack looks this frame in one context (a screen slot, the first-person hand, an
 * entity's hand, the ground): its model, the enchantment glint, and a tint.
 *
 * <p>Asked once per stack, context and frame, when the item is about to be drawn, and kept for the
 * rest of the frame.
 *
 * <p><b>The cache key is stable by design.</b> The renderer keeps what it built for an item (the
 * model's vertex lists, the held-item templates) by the model object, the glint and the color. So
 * <b>hand out models you keep</b> (looked up once after a resource reload, not built per call) and
 * fixed colors: the first frame builds, the following ones reuse. A tinted item is drawn with a
 * vertex list of that color; the held item of the Stein player pose leaves tinted items to the
 * game's path (correct, a little slower).
 *
 * <pre>
 * ItemAppearance.register((stack, out) -&gt; {
 *     if (out.context() == ItemAppearance.Context.GUI &amp;&amp; isLocked(stack)) {
 *         out.tint(0x808080).glint(ItemAppearance.Glint.OFF);
 *     }
 * });
 * </pre>
 *
 * <p>Providers run in priority order, lower first; the last one to set a field wins. Game thread
 * only.
 */
@Experimental(since = "0.2.0")
public final class ItemAppearance {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Where the item is drawn. */
    @Experimental(since = "0.2.0")
    public enum Context {
        /** Anything below not covering it (item frames, thrown items, armor stands...). */
        OTHER,
        /** A slot of a screen, the hotbar included. */
        GUI,
        /** The camera player's hand, in first person. */
        FIRST_PERSON,
        /** In an entity's hand, seen from outside. */
        THIRD_PERSON,
        /** Dropped on the ground. */
        GROUND
    }

    /** The enchantment glint. */
    @Experimental(since = "0.2.0")
    public enum Glint {
        /** As the game decides (enchanted, potions, golden apples...). */
        GAME,
        /** Always. */
        ON,
        /** Never. */
        OFF
    }

    /** Describes a stack's look; called once per stack, context and frame. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per frame for each one, the first time a renderer needs it.
         *
         * @param stack the stack about to be drawn
         * @param out its look so far (the game's model, then the earlier providers'); change what
         *     you want
         */
        void appearance(ItemStack stack, ItemAppearance out);
    }

    private Context context = Context.OTHER;
    private IBakedModel model;
    private Glint glint = Glint.GAME;
    private int tint;

    /** For the Loader: one is reused for every stack. */
    public ItemAppearance() {}

    /**
     * Registers a provider with {@link #DEFAULT_PRIORITY}.
     *
     * @param provider called once per stack, context and frame
     * @return the handle that removes it
     */
    public static Registration register(Provider provider) {
        return register(DEFAULT_PRIORITY, provider);
    }

    /**
     * Registers a provider.
     *
     * @param priority lower runs first; a later provider can override what an earlier one set
     * @param provider called once per stack, context and frame
     * @return the handle that removes it
     */
    public static Registration register(int priority, Provider provider) {
        return DrawHost.INSTANCE.itemAppearance(priority, provider);
    }

    /** Back to the game's look in {@code context}, with the game's {@code model} (the Loader). */
    public void reset(Context context, IBakedModel model) {
        this.context = context;
        this.model = model;
        glint = Glint.GAME;
        tint = 0;
    }

    /** Where the item is drawn. */
    public Context context() {
        return context;
    }

    /** The model so far: the game's choice, or an earlier provider's. */
    public IBakedModel model() {
        return model;
    }

    /**
     * Draws the item with another model.
     *
     * @param model a model you keep (see the class comment); null keeps the current one
     * @return this
     */
    public ItemAppearance model(IBakedModel model) {
        if (model != null) {
            this.model = model;
        }
        return this;
    }

    /** The glint so far. */
    public Glint glint() {
        return glint;
    }

    /**
     * The enchantment glint.
     *
     * @param glint {@link Glint#GAME}, {@link Glint#ON} or {@link Glint#OFF}
     * @return this
     */
    public ItemAppearance glint(Glint glint) {
        this.glint = glint != null ? glint : Glint.GAME;
        return this;
    }

    /** The tint so far, RGB (0: the game's colors). */
    public int tint() {
        return tint;
    }

    /**
     * Multiplies the whole model by a color (replacing the game's own item colors, such as dyed
     * leather or potions).
     *
     * @param rgb the color; 0 goes back to the game's colors
     * @return this
     */
    public ItemAppearance tint(int rgb) {
        tint = rgb & 0xFFFFFF;
        return this;
    }
}
