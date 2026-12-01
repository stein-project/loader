/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

/**
 * Helpers of the Stein Loader API: ready-made answers to what many mods do, written the way any mod
 * could write them.
 *
 * <p>This module compiles only against the public API (events, draw descriptions, services) and the
 * game's own classes: the build gives it nothing else, so each helper is something a third party
 * could write with {@code Events.on}, the descriptions and mixins. Read their source as examples of
 * the API.
 *
 * <ul>
 *   <li>{@link dev.xavier.stein.loader.api.helpers.Gameplay}: sprint and hit switches (on the
 *       {@code MissPenalty}, {@code HitSlowdown} and {@code PlayerMove} events);
 *   <li>{@link dev.xavier.stein.loader.api.helpers.ClickQueue}: inventory clicks spread over the
 *       ticks; {@link dev.xavier.stein.loader.api.helpers.VirtualContainer}: containers without
 *       their screen; {@link dev.xavier.stein.loader.api.helpers.InventoryHelpers}: searches,
 *       armour and multi-click moves;
 *   <li>{@link dev.xavier.stein.loader.api.helpers.Relations}: who is ally or enemy, shared by
 *       every mod; {@link dev.xavier.stein.loader.api.helpers.PlayerGroups}: a player's group (the
 *       bracketed tag servers show);
 *   <li>{@link dev.xavier.stein.loader.api.helpers.Raycast}: every entity on the line of aim, with
 *       options;
 *   <li>{@link dev.xavier.stein.loader.api.helpers.ChatText}: text components as values; {@link
 *       dev.xavier.stein.loader.api.helpers.Colors}: color arithmetic and the game's color codes;
 *   <li>small conveniences next to the API classes: {@link
 *       dev.xavier.stein.loader.api.helpers.EffectHelpers}, {@link
 *       dev.xavier.stein.loader.api.helpers.ScreenHelpers}, {@link
 *       dev.xavier.stein.loader.api.helpers.TerrainHelpers}, {@link
 *       dev.xavier.stein.loader.api.helpers.WorldRenderHelpers}.
 * </ul>
 *
 * <p><b>Listeners.</b> A helper that needs an event registers its listener the first time it is
 * used (until then the event costs nothing), as the mod that called it would ({@code Events.on}
 * gives it the owner of the call in progress): when that mod is turned off, the listener stops with
 * it. Helpers are shared: there is one Gameplay, one click queue and one Relations for every mod.
 *
 * <p>Everything here is {@code @Experimental(since = "0.2.0")}, versioned with the rest of the
 * Stein Loader API.
 */
package dev.xavier.stein.loader.api.helpers;
