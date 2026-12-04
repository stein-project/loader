/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinmiss;

import dev.xavier.stein.loader.api.SteinMod;

/**
 * Test mod (bench only): its mixin injects into a method that does not exist, with require 1. Only
 * this mod must stop; the game and the other mods carry on.
 */
public final class MixinMiss implements SteinMod {}
