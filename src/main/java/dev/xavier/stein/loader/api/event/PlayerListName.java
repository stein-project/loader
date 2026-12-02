/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * A player's name in the Tab list, for every line every frame while the list shows: answer quickly,
 * and hand back the same string when nothing changed.
 *
 * <p>Replaces {@code SteinMod.onPlayerListName}.
 *
 * <p><b>Contract.</b> Fires when the game reaches this point, on the game thread; each listener
 * gets the value the one before it left.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.AT, capabilities = Capability.MODIFY, chain = Chain.CHAIN)
public final class PlayerListName extends Event {

    static final Point<PlayerListName> POINT =
            new Point<>(
                    PlayerListName.class, PlayerListName::new, 0, Profiler.Phase.HOOKS.ordinal());

    NetworkPlayerInfo info;
    String name;

    PlayerListName() {}

    void set(NetworkPlayerInfo info, String name) {
        this.info = info;
        this.name = name;
    }

    @Override
    void clear() {
        this.info = null;
        this.name = null;
    }

    /** Returns the player's entry. */
    public NetworkPlayerInfo info() {
        return info;
    }

    /** Returns the name to show (formatted text). */
    public String name() {
        return name;
    }

    /** Sets the name to show (formatted text). */
    public void name(String name) {
        this.name = name;
    }
}
