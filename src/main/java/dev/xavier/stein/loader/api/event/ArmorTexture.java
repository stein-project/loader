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
import net.minecraft.util.ResourceLocation;

/**
 * The texture of a worn armor piece (LayerArmorBase.getArmorResource and the Stein player pose),
 * for every piece drawn: hand back a stable location.
 *
 * <p>Replaces {@code SteinMod.onArmorTexture}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.REPLACE, chain = Chain.CHAIN)
public final class ArmorTexture extends Event {

    static final Point<ArmorTexture> POINT =
            new Point<>(ArmorTexture.class, ArmorTexture::new, 0, Profiler.Phase.HOOKS.ordinal());

    ItemStack stack;
    int layer;
    String overlay;
    ResourceLocation texture;

    ArmorTexture() {}

    void set(ItemStack stack, int layer, String overlay, ResourceLocation texture) {
        this.stack = stack;
        this.layer = layer;
        this.overlay = overlay;
        this.texture = texture;
    }

    @Override
    void clear() {
        this.stack = null;
        this.overlay = null;
        this.texture = null;
    }

    /** Returns the armor piece. */
    public ItemStack stack() {
        return stack;
    }

    /** Returns 1, or 2 for leggings. */
    public int layer() {
        return layer;
    }

    /** Returns null, or the layer's name ("overlay" for dyed leather). */
    public String overlay() {
        return overlay;
    }

    /** Returns the texture to draw it with. */
    public ResourceLocation texture() {
        return texture;
    }

    /** Sets the texture to draw it with. */
    public void texture(ResourceLocation texture) {
        this.texture = texture;
    }
}
