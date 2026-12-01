/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;

/**
 * A provider or drawer registered with one of the drawing descriptions: keep it to take the
 * registration back.
 *
 * <pre>
 * Registration r = EntityAppearance.register((entity, out) -&gt; ...);
 * ...
 * r.remove(); // the entities look as before from the next frame on
 * </pre>
 */
@Experimental(since = "0.2.0")
@FunctionalInterface
public interface Registration {

    /**
     * Removes the registration. Takes effect from the next frame (a look already computed for this
     * frame stays). Calling it again does nothing.
     */
    void remove();
}
