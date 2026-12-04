/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import java.util.Collections;
import java.util.List;

/**
 * The Loader core's metadata of this session: every mod of the list (the game's parts, the loaded,
 * the disabled, the failed and the refused ones), their versions and their entry instances.
 */
public final class ModList {

    private static volatile List<ModInfo> mods = Collections.emptyList();

    private ModList() {}

    /** Set once the Loader has started the mods. */
    static void set(List<ModInfo> all) {
        mods = Collections.unmodifiableList(all);
    }

    /** Every mod of the list, in the menu's order. */
    public static List<ModInfo> all() {
        return mods;
    }

    /** The mod with this id, or null. */
    public static ModInfo byId(String id) {
        for (ModInfo m : mods) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** Is the mod running in this session (loaded at the start, not failed since)? */
    public static boolean isLoaded(String id) {
        ModInfo m = byId(id);
        return m != null && (m.state() == ModInfo.State.LOADED || m.builtIn());
    }

    /** The instances of the mod's entry classes ({@code "entry"} of steinmod.json). */
    public static List<Object> entrypoints(String id) {
        ModInfo m = byId(id);
        return m == null ? Collections.emptyList() : Collections.unmodifiableList(m.instances);
    }
}
