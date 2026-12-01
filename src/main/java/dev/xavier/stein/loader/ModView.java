/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.loader.api.SteinMod;

import net.minecraft.client.resources.I18n;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the Loader API adds to a mod of the list ({@link ModInfo}, which belongs to the Loader
 * core): its update notice and its configuration screen.
 */
public final class ModView {

    /** The newer version found by {@link ModUpdates}, by mod id. */
    private static final Map<String, ModUpdates.Update> UPDATES = new ConcurrentHashMap<>();

    /** Whether each mod has a configuration screen, by mod id (found once). */
    private static final Map<String, Boolean> CONFIG = new ConcurrentHashMap<>();

    private ModView() {}

    static void update(ModInfo m, ModUpdates.Update u) {
        if (u == null) {
            UPDATES.remove(m.id);
        } else {
            UPDATES.put(m.id, u);
        }
    }

    /** The newer version of this mod, or null. */
    public static ModUpdates.Update update(ModInfo m) {
        return UPDATES.get(m.id);
    }

    /** The update notice in the player's language, or null. */
    public static String updateText(ModInfo m) {
        ModUpdates.Update u = update(m);
        if (u == null) {
            return null;
        }
        return u.needsLoader.isEmpty()
                ? I18n.format("steinloader.mod.update", u.version)
                : I18n.format("steinloader.mod.updateLoader", u.version, u.needsLoader);
    }

    /** Whether some entry of the mod overrides {@link SteinMod#configScreen}. */
    public static boolean hasConfig(ModInfo m) {
        return CONFIG.computeIfAbsent(
                m.id,
                id -> {
                    boolean has = false;
                    for (Object o : m.instances) {
                        try {
                            has |=
                                    o instanceof SteinMod
                                            && o.getClass()
                                                            .getMethod("configScreen", Object.class)
                                                            .getDeclaringClass()
                                                    != SteinMod.class;
                        } catch (NoSuchMethodException e) {
                            // cannot happen: the method belongs to the interface
                        }
                    }
                    return has;
                });
    }

    static Object configScreen(ModInfo m, Object parent) {
        for (Object o : m.instances) {
            if (o instanceof SteinMod mod) {
                Object s = mod.configScreen(parent);
                if (s != null) {
                    return s;
                }
            }
        }
        return null;
    }
}
