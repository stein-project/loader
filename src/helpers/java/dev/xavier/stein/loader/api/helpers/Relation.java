/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;

/** What a player is to you ({@link Relations}). */
@Experimental(since = "0.2.0")
public enum Relation {
    /** Nothing was registered and there is no provider: unknown. */
    NONE,
    /** You. */
    SELF,
    /**
     * In your group (clan, team, guild — the name is up to whoever registers: {@link
     * Relations#setGroup}).
     */
    GROUP,
    /** An ally. */
    ALLY,
    /** An enemy. */
    ENEMY,
    /** Known to be neither ally nor enemy. */
    NEUTRAL;

    /** Is it on your side (you, your group, an ally)? */
    public boolean friendly() {
        return this == SELF || this == GROUP || this == ALLY;
    }
}
