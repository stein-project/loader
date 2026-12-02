/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.audio.ISound;

/**
 * A sound is about to play (SoundHandler.playSound). Hand another sound, or cancel to stay silent.
 *
 * <p>Replaces {@code SteinMod.onPlaySound}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; each listener gets the value
 * the one before it left; a cancel ends the chain.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.REPLACE, Capability.CANCEL},
        chain = Chain.CHAIN)
public final class SoundPlay extends CancellableEvent {

    static final Point<SoundPlay> POINT =
            new Point<>(SoundPlay.class, SoundPlay::new, 0, Profiler.Phase.HOOKS.ordinal());

    ISound sound;

    SoundPlay() {}

    void set(ISound sound) {
        this.sound = sound;
    }

    @Override
    void clear() {
        this.sound = null;
    }

    /** Returns the sound. */
    public ISound sound() {
        return sound;
    }

    /** Sets the sound. */
    public void sound(ISound sound) {
        this.sound = sound;
    }
}
