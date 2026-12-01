/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinbadjson;

import dev.xavier.stein.loader.api.SteinMod;

/**
 * Test mod (bench only): its mixin configuration is nested deeper than any real one. The launch
 * must refuse it with a reason, and the game start as usual.
 */
public final class MixinBadJson implements SteinMod {}
