/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The fixed contract of an event class: when it fires relative to the game's action, what a
 * listener may do, how listeners are chained and on which thread. The Loader dispatches by it (a
 * cancel ends {@link Chain#CHAIN} and {@link Chain#FIRST_WINS}, never {@link Chain#ALL}), and it is
 * the same in every version: a change is a new event.
 */
@Experimental(since = "0.2.0")
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EventContract {

    /** When it fires relative to the game's own action. */
    Phase phase();

    /** What a listener may do; {@link Capability#OBSERVE} is implied. */
    Capability[] capabilities() default {};

    /** How the listeners are chained. */
    Chain chain();

    /** The thread it fires on. */
    EventThread thread() default EventThread.GAME;
}
