/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.hooks.GameHooks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The blocks marked for the model hook through the older Host call ({@code watchBlockModel}), per
 * mod: taken back while the mod is off (and marked again when it comes back), and for good when it
 * is removed, so a chunk build does not keep sending them through the hook. The draw descriptions'
 * own marks ({@code BlockRules}) clean up after themselves.
 */
final class BlockMarks {

    /** The blocks of each mod that is off now, to mark again on resume. */
    private static final Map<String, List<Object>> PARKED = new HashMap<>();

    private BlockMarks() {}

    /** The source a mod's marks are made under. */
    static String source(String modId) {
        return "mod:" + modId;
    }

    /** What is off changed: the marks of mods now off are parked, those coming back restored. */
    static void off(Set<String> wasOff, Set<String> off) {
        for (String id : off) {
            if (!wasOff.contains(id)) {
                List<Object> blocks = GameHooks.unwatchBlockModels(source(id));
                if (!blocks.isEmpty()) {
                    PARKED.put(id, blocks);
                }
            }
        }
        PARKED.entrySet()
                .removeIf(
                        e -> {
                            if (off.contains(e.getKey())) {
                                return false;
                            }
                            for (Object block : e.getValue()) {
                                GameHooks.watchBlockModel(source(e.getKey()), block, true);
                            }
                            return true;
                        });
    }

    /** The mod is gone (it failed while starting): its marks go with it. */
    static void removed(String modId) {
        PARKED.remove(modId);
        GameHooks.unwatchBlockModels(source(modId));
    }
}
