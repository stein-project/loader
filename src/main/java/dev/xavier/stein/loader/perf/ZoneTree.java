/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.loader.api.Profiler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The Bridge's phases of the frame as a tree: each phase followed by the ones inside it, with its
 * depth, in the Bridge's order otherwise.
 */
final class ZoneTree {

    /** A phase and how many phases it is inside of. */
    record Entry(Profiler.Zone zone, int depth) {}

    private static final int MAX_DEPTH = 4;

    private ZoneTree() {}

    static List<Entry> of(List<Profiler.Zone> zones) {
        List<Entry> out = new ArrayList<>(zones.size());
        add(zones, null, 0, out);
        return out;
    }

    private static void add(List<Profiler.Zone> zones, String parent, int depth, List<Entry> out) {
        if (depth > MAX_DEPTH) {
            return;
        }
        for (Profiler.Zone z : zones) {
            if (Objects.equals(z.parent, parent)) {
                out.add(new Entry(z, depth));
                add(zones, z.name, depth + 1, out);
            }
        }
    }
}
