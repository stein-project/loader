/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Effects;
import dev.xavier.stein.loader.api.Experimental;

import net.minecraft.util.StringUtils;

/**
 * Small conveniences over {@link Effects}.
 *
 * <p>Built only on the public API and the game's own classes. Any thread.
 */
@Experimental(since = "0.2.0")
public final class EffectHelpers {

    private EffectHelpers() {}

    /**
     * The remaining time as the game writes it ("1:30"; "**:**" if endless).
     *
     * @param e the effect
     * @return the text
     */
    public static String durationText(Effects.Effect e) {
        return e.permanent ? "**:**" : StringUtils.ticksToElapsedTime(e.duration);
    }
}
