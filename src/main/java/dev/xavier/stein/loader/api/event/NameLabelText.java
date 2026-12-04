/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.entity.Entity;
import net.minecraft.util.IChatComponent;

/**
 * The name drawn above a living entity's head, for every entity every frame: answer quickly, and
 * hand back the same object when nothing changed (the label's text cache depends on it). For the
 * label's look use {@code NameLabelStyle} and {@code NameLabelDecor}.
 *
 * <p>Replaces {@code SteinMod.onNametag}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class NameLabelText extends Event {

    static final Point<NameLabelText> POINT =
            new Point<>(NameLabelText.class, NameLabelText::new, 0, Profiler.Phase.HOOKS.ordinal());

    Entity entity;
    IChatComponent name;

    NameLabelText() {}

    void set(Entity entity, IChatComponent name) {
        this.entity = entity;
        this.name = name;
    }

    @Override
    void clear() {
        this.entity = null;
        this.name = null;
    }

    /** Returns the entity. */
    public Entity entity() {
        return entity;
    }

    /** Returns the name above its head; empty text hides the label. */
    public IChatComponent name() {
        return name;
    }

    /** Sets the name above its head; empty text hides the label. */
    public void name(IChatComponent name) {
        this.name = name;
    }
}
