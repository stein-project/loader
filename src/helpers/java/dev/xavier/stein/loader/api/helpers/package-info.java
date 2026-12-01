/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

/**
 * Shortcuts of the Stein Loader API: ready-made answers to what many mods do (gameplay state, the
 * click queue, relations between players, target queries, chat utilities).
 *
 * <p>This module compiles only against the public API and the game (the build gives it nothing
 * else), so each shortcut is something any mod could write with events and mixins. The shortcuts
 * still living in {@code dev.xavier.stein.loader.api} move here as the mods that call them are
 * converted.
 */
package dev.xavier.stein.loader.api.helpers;
