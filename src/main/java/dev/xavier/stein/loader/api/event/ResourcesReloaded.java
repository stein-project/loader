/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

/**
 * The resources were (re)loaded: models and the texture atlas are ready (after
 * ModelManager.onResourceManagerReload). Fires at start and on every resource reload (F3+T, a
 * resource pack change).
 *
 * <p>Replaces {@code SteinMod.onModelsReloaded}.
 *
 * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.POST, chain = Chain.ALL)
public final class ResourcesReloaded extends Event {

    static final Point<ResourcesReloaded> POINT =
            new Point<>(
                    ResourcesReloaded.class,
                    ResourcesReloaded::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    ResourcesReloaded() {}
}
