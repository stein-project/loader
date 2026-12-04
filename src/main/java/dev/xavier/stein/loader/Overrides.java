/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

/**
 * Which hooks a Bridge listener (the Lens) implements itself, worked out once when it is adopted:
 * only those become listeners of the dispatcher ({@link AdoptedSinks}), so a hook it keeps at the
 * interface's default costs nothing.
 */
final class Overrides {

    private Overrides() {}

    /**
     * Whether the object's class declares {@code name(params)} instead of the interface's default.
     */
    static boolean overrides(Object o, Class<?> base, String name, Class<?>... params) {
        try {
            return o.getClass().getMethod(name, params).getDeclaringClass() != base;
        } catch (Throwable e) {
            // A class whose methods cannot be listed (a missing type in a signature): ask it, as
            // before, and let the dispatch report what goes wrong.
            return true;
        }
    }
}
