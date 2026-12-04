/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;

/**
 * The model an item is drawn with (ItemModelMesher.getItemModel, every item drawn): hand back a
 * stable model per stack (the same object every frame), or the item caches stop working. For glint,
 * color and per-context looks prefer {@code ItemAppearance}.
 *
 * <p>Replaces {@code SteinMod.onItemModel}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.REPLACE, chain = Chain.CHAIN)
public final class ItemModelSelect extends Event {

    static final Point<ItemModelSelect> POINT =
            new Point<>(
                    ItemModelSelect.class, ItemModelSelect::new, 0, Profiler.Phase.HOOKS.ordinal());

    ItemStack stack;
    IBakedModel model;

    ItemModelSelect() {}

    void set(ItemStack stack, IBakedModel model) {
        this.stack = stack;
        this.model = model;
    }

    @Override
    void clear() {
        this.stack = null;
        this.model = null;
    }

    /** Returns the item. */
    public ItemStack stack() {
        return stack;
    }

    /** Returns the model to draw it with. */
    public IBakedModel model() {
        return model;
    }

    /** Sets the model to draw it with. */
    public void model(IBakedModel model) {
        this.model = model;
    }
}
