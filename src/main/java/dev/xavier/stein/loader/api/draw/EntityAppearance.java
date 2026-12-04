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
 * How an entity looks this frame: visible, a ghost or hidden; a tint; an outline color; which parts
 * are left out (armor per slot, held item, cape, name label, the game's F3+B box); and a visual
 * scale.
 *
 * <p>The Stein renderer draws players, mobs and name labels on its own fast paths, where "draw
 * something before or after the entity" does not exist. Instead, a mod <b>describes</b> the look
 * and every path applies it. The description is asked <b>once per entity per frame</b>, the first
 * time any path needs it, and kept for the rest of the frame.
 *
 * <pre>
 * Registration r = EntityAppearance.register((entity, out) -&gt; {
 *     if (entity instanceof EntityPlayer &amp;&amp; isAlly((EntityPlayer) entity)) {
 *         out.ghost(0.1F).tint(0x6055FF55).hide(EntityAppearance.CAPE);
 *     }
 * });
 * </pre>
 *
 * <p><b>Providers</b> run in priority order, lower first (default {@link #DEFAULT_PRIORITY}); each
 * receives the same {@code out}, already changed by the ones before, and may change any field
 * again: the last one to set a field wins. {@code out} starts at the game's look every frame.
 *
 * <p><b>Cost:</b> with no provider registered nothing is asked and nothing is kept. A provider runs
 * for every entity drawn in every frame: answer from fields, without allocating or looking things
 * up by name. Keep {@code out} only for the call.
 *
 * <p>Game thread only. Only the picture changes: the hit box, the server and every other mod see
 * the entity as it is.
 */
@Experimental(since = "0.2.0")
public final class EntityAppearance {

    /** The priority of {@link #register(Provider)}. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** Parts, for {@link #hide} and {@link #show}: the helmet slot (and a block or skull there). */
    public static final int HELMET = 1;

    /** The chestplate slot. */
    public static final int CHESTPLATE = 1 << 1;

    /** The leggings slot. */
    public static final int LEGGINGS = 1 << 2;

    /** The boots slot. */
    public static final int BOOTS = 1 << 3;

    /** The four armor slots. */
    public static final int ARMOR = HELMET | CHESTPLATE | LEGGINGS | BOOTS;

    /** The item in hand. */
    public static final int HELD_ITEM = 1 << 4;

    /** The cape. */
    public static final int CAPE = 1 << 5;

    /** The name label above the head. */
    public static final int NAME_LABEL = 1 << 6;

    /** The game's own F3+B box (a mod that draws its own hit boxes leaves the game's out). */
    public static final int GAME_HITBOX = 1 << 7;

    private static final int ALL_PARTS = (1 << 8) - 1;

    /** The default ghost alpha: fainter than the 15% the game uses for an invisible teammate. */
    public static final float DEFAULT_GHOST_ALPHA = 0.08F;

    /** Whether the entity is drawn, and how. */
    @Experimental(since = "0.2.0")
    public enum Visibility {
        /** Drawn as the game draws it. */
        VISIBLE,
        /**
         * Drawn faint, without writing depth, and without armor, held item, cape, fire, potion
         * particles or the damage flash: whoever is behind stays visible.
         */
        GHOST,
        /** Not drawn at all: body, armor, name label and shadow. */
        HIDDEN
    }

    /** Describes an entity's look; called once per entity per frame. */
    @Experimental(since = "0.2.0")
    @FunctionalInterface
    public interface Provider {

        /**
         * Called once per frame for each one, the first time a renderer needs it.
         *
         * @param entity the entity about to be drawn
         * @param out its look so far (the game's, then the earlier providers'); change what you
         *     want
         */
        void appearance(Entity entity, EntityAppearance out);
    }

    private Visibility visibility = Visibility.VISIBLE;
    private float ghostAlpha = DEFAULT_GHOST_ALPHA;
    private int tint;
    private boolean tintOverDamage;
    private int outline;
    private int hiddenParts;
    private float scale = 1.0F;

    /** For the Loader: one is reused for every entity. */
    public EntityAppearance() {}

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
        return DrawHost.INSTANCE.entityAppearance(priority, provider);
    }

    /** Back to the game's look (the Loader calls it before the providers). */
    public void reset() {
        visibility = Visibility.VISIBLE;
        ghostAlpha = DEFAULT_GHOST_ALPHA;
        tint = 0;
        tintOverDamage = false;
        outline = 0;
        hiddenParts = 0;
        scale = 1.0F;
    }

    /** The visibility so far. */
    public Visibility visibility() {
        return visibility;
    }

    /**
     * Drawn as the game draws it (undoes an earlier provider's ghost or hiding).
     *
     * @return this
     */
    public EntityAppearance visible() {
        visibility = Visibility.VISIBLE;
        return this;
    }

    /**
     * A ghost with the {@link #DEFAULT_GHOST_ALPHA}.
     *
     * @return this
     */
    public EntityAppearance ghost() {
        return ghost(DEFAULT_GHOST_ALPHA);
    }

    /**
     * A ghost: faint, without armor, held item and cape.
     *
     * @param alpha its opacity, 0.01 to 1
     * @return this
     */
    public EntityAppearance ghost(float alpha) {
        visibility = Visibility.GHOST;
        ghostAlpha =
                Float.isFinite(alpha)
                        ? Math.max(0.01F, Math.min(1.0F, alpha))
                        : DEFAULT_GHOST_ALPHA;
        return this;
    }

    /**
     * Not drawn at all.
     *
     * @return this
     */
    public EntityAppearance hidden() {
        visibility = Visibility.HIDDEN;
        return this;
    }

    /** The ghost's alpha. */
    public float ghostAlpha() {
        return ghostAlpha;
    }

    /** The tint so far, ARGB (0: none). */
    public int tint() {
        return tint;
    }

    /**
     * Tints the whole entity (body and armor), as the game tints it red on damage; the damage red
     * still wins while it lasts, unless {@link #tintOverDamage(boolean)} is set.
     *
     * @param argb the color, its alpha is how strong (0x80FF0000: half red); 0 removes the tint
     * @return this
     */
    public EntityAppearance tint(int argb) {
        tint = argb;
        return this;
    }

    /**
     * Whether the tint stays on while the entity is red from damage (see {@link
     * #tintOverDamage(boolean)}).
     */
    @Experimental(since = "0.2.0")
    public boolean tintOverDamage() {
        return tintOverDamage;
    }

    /**
     * Keeps the {@link #tint(int) tint} on while the entity is red from damage (and while it dies):
     * the damage red is drawn first and the tint over it, on the body, the armor and the other
     * layers, so a tinted entity in a fight stays recognizable instead of turning plain red at
     * every hit. It applies everywhere the entity is drawn (Stein GFX draws every entity, in the
     * world and in screens). Without a tint it changes nothing. Reset every frame, like the other
     * fields; a later provider may turn it back off.
     *
     * @param on whether the tint goes over the damage red
     * @return this
     */
    @Experimental(since = "0.2.0")
    public EntityAppearance tintOverDamage(boolean on) {
        tintOverDamage = on;
        return this;
    }

    /** The outline color so far, ARGB (0: none). */
    public int outline() {
        return outline;
    }

    /**
     * An outline around the entity, drawn over the world after the entities.
     *
     * @param argb the line's color; 0 removes it
     * @return this
     */
    public EntityAppearance outline(int argb) {
        outline = argb;
        return this;
    }

    /** The parts left out so far (bits of {@link #HELMET} ... {@link #GAME_HITBOX}). */
    public int hiddenParts() {
        return hiddenParts;
    }

    /**
     * Leaves parts out.
     *
     * @param parts bits of {@link #HELMET} ... {@link #GAME_HITBOX}
     * @return this
     */
    public EntityAppearance hide(int parts) {
        hiddenParts |= parts & ALL_PARTS;
        return this;
    }

    /**
     * Shows parts an earlier provider left out.
     *
     * @param parts bits of {@link #HELMET} ... {@link #GAME_HITBOX}
     * @return this
     */
    public EntityAppearance show(int parts) {
        hiddenParts &= ~parts;
        return this;
    }

    /** The visual scale so far; 1 = the game's. */
    public float scale() {
        return scale;
    }

    /**
     * Draws the entity bigger or smaller, about its feet. The hit box stays the game's.
     *
     * @param scale 0.1 to 4; 1 = the game's
     * @return this
     */
    public EntityAppearance scale(float scale) {
        this.scale = Float.isFinite(scale) ? Math.max(0.1F, Math.min(4.0F, scale)) : 1.0F;
        return this;
    }
}
