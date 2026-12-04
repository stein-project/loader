/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

/**
 * A listener of one event type, registered with {@link Events#on(Class, EventListener)}.
 *
 * @param <E> the event type
 */
@Experimental(since = "0.2.0")
@FunctionalInterface
public interface EventListener<E> {

    /**
     * Receives the event. The object is reused by the next firing: keep it only for this call.
     *
     * @param event the event, filled for this firing
     */
    void on(E event);
}
