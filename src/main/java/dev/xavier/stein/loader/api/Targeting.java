/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

import dev.xavier.stein.loader.api.spi.Host;

/**
 * Aim and attack: what the game aims at, its reach, and the attack sent by the mod.
 *
 * <p>The pieces combine. <b>Protecting</b> an entity: cancel the {@code AttackEntity} event (and
 * {@code InteractEntity}). <b>Hitting through</b>: cancel the hit on the ally, look along the line
 * of aim ({@code helpers.Raycast}) and send {@link #attack} to the first one in line that is not an
 * ally. The attack here is the game's ({@code PlayerControllerMP.attackEntity}): the server
 * receives the same packet as a click, and checks the reach.
 *
 * <p>Call from the game thread.
 */
@Experimental(since = "0.1.15")
public final class Targeting {

    private Targeting() {}

    /** The game's entity attack reach: 3 blocks, 6 in creative. */
    public static double attackReach() {
        return Host.INSTANCE.attackReach();
    }

    /** The entity the game is aiming at right now (the objectMouseOver), or null. */
    public static Object pointedEntity() {
        return Host.INSTANCE.pointedEntity();
    }

    /**
     * Hits the entity like the game's click, without swinging the arm ({@link #swing}) — the click
     * does both. It does not go through the {@code AttackEntity} event: it is for whoever cancelled
     * a hit there and sends another.
     *
     * @return false without a player or without an entity
     */
    public static boolean attack(Object entity) {
        return Host.INSTANCE.attack(entity);
    }

    /**
     * Swings the player's arm (the server sees the animation), as the click does before the hit.
     */
    public static void swing() {
        Host.INSTANCE.swing();
    }

    /**
     * Interacts with the entity like the game's right click (mount, trade...). It does not go
     * through the {@code InteractEntity} event.
     *
     * @return what the game returns: true if the interaction happened
     */
    public static boolean interact(Object entity) {
        return Host.INSTANCE.interact(entity);
    }
}
