/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/**
 * A registered listener ({@link Events#on(Class, EventListener)}): keep it to take the listener
 * back.
 */
@Experimental(since = "0.2.0")
@FunctionalInterface
public interface Subscription {

    /**
     * Removes the listener. A firing already running may still reach it once; from the next firing
     * on, it is not called. Calling it again does nothing.
     */
    void remove();
}
