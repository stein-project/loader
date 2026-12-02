/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.SteinBridge;
import dev.xavier.stein.bridge.core.Log;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Finds the mods in the mods folder and decides which ones may run, and prepares the jar each one
 * loads from. Runs before the game (from the launch, {@link Boot}), so it touches no game class:
 * one loaded now would escape the mods' mixins.
 */
final class ModDiscovery {

    private ModDiscovery() {}

    /**
     * Scans the mods folder, adds every jar found to {@code all} and returns those that are neither
     * rejected nor disabled.
     */
    static List<ModInfo> scanAndFilter(
            File dir, List<ModInfo> all, Set<String> disabled, String loaderVersion) {
        Set<String> ids = new HashSet<>();
        for (ModInfo m : all) {
            ids.add(m.id);
        }
        String bridge = Versions.bridge();
        boolean oldBridge = !Versions.atLeast(bridge, LoaderVersion.MIN_BRIDGE);
        if (oldBridge) {
            Log.info(
                    "loader",
                    SteinBridge.NAME
                            + " "
                            + bridge
                            + " is older than the "
                            + LoaderVersion.MIN_BRIDGE
                            + " that Stein Loader "
                            + loaderVersion
                            + " requires: no mod will be loaded");
        }
        List<ModInfo> enabled = new ArrayList<>();
        for (ModInfo m : ModScanner.scan(dir, loaderVersion)) {
            if ("steinaltmanager".equals(m.id) || "steinreconnect".equals(m.id)) {
                // Both became Connect in 0.1.0, which reads each one's configuration once.
                m.reject("steinloader.reject.merged", "Connect");
            } else if ("steinprofiler".equals(m.id)) {
                // Up to 0.1.x the Profiler was a mod; now it is Stein's Performance page (Panel).
                m.reject("steinloader.reject.merged", "Stein Loader");
                Log.info("loader", "the Profiler mod is now part of Stein Loader: ignored " + m.id);
            } else if ("steinlens".equals(m.id)) {
                // Up to 0.0.12 Lens was a mod; now it belongs to the Bridge (Video settings).
                m.reject("steinloader.reject.merged", SteinBridge.NAME);
            } else if (!m.rejected() && !ids.add(m.id)) {
                m.reject("steinloader.reject.duplicate", m.id);
            } else if (oldBridge && !m.rejected()) {
                m.reject("steinloader.reject.bridge", LoaderVersion.MIN_BRIDGE, bridge);
            }
            all.add(m);
            if (m.rejected()) {
                continue;
            }
            if (disabled.contains(m.id)) {
                m.state = ModInfo.State.DISABLED;
                Log.info("loader", "disabled: " + m.id);
            } else {
                enabled.add(m);
            }
        }
        return enabled;
    }

    /**
     * The jar each mod loads from (its .jar copy, adapted to the Bridge when it asks for it).
     * Whoever cannot get in leaves {@code mods}: FAILED when adapting failed, rejected when it
     * calls old OpenGL directly.
     *
     * @return the jars, in the order of what stays in {@code mods}
     */
    static List<URL> urls(List<ModInfo> mods, File gameDir) {
        List<URL> urls = new ArrayList<>();
        for (Iterator<ModInfo> it = mods.iterator(); it.hasNext(); ) {
            ModInfo m = it.next();
            try {
                // A .jar copy: mods that scan themselves only recognize a jar by its extension.
                URL url = ModCache.url(m.file, m.patch, gameDir);
                // Drawing goes through the Stein API only. A mod that calls OpenGL, the GL
                // state cache or the Tessellator directly (mixins included) draws nothing or
                // breaks the recorded frame: it stays out, in the list, with the first call found.
                // Read from the jar as built (ModPatch would hide some calls).
                String direct = m.file.isFile() ? DirectGl.first(m.file) : null;
                if (direct != null) {
                    m.reject("steinloader.reject.directGl", direct);
                    Log.info(
                            "loader",
                            m.id
                                    + " left out: it draws with OpenGL directly ("
                                    + direct
                                    + "); mods draw through the Stein API");
                    it.remove();
                    continue;
                }
                // Stein GFX draws everything: a mod that calls old OpenGL directly would bring the
                // game down, so it stays out, in the list.
                String old = LegacyGl.firstMissing(new File(url.toURI()));
                if (old != null) {
                    m.reject("steinloader.reject.legacyGl", old);
                    Log.info(
                            "loader",
                            m.id
                                    + " left out: it calls old OpenGL ("
                                    + old
                                    + "), which Stein GFX does not have");
                    it.remove();
                    continue;
                }
                urls.add(url);
            } catch (IOException | URISyntaxException | RuntimeException e) {
                Log.info("loader", m.id + " failed to load: " + e);
                m.state = ModInfo.State.FAILED;
                m.error = e.toString();
                it.remove();
            }
        }
        return urls;
    }
}
