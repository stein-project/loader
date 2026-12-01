/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.loader.launch.BootMod;
import dev.xavier.stein.loader.launch.ModSource;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The Loader's answer to the launch ({@link ModSource}): before the game exists, it reads the mods
 * folder and the Loader's configuration, decides which mods are enabled and prepares their jars,
 * exactly as the Loader used to do once the game was up. The Loader picks the result up when the
 * game starts ({@link #take}).
 *
 * <p>Runs inside the game's class loader, but before any game class may load: it only uses what
 * reads files (ModDiscovery, ModScanner, ModCache, ModPatch, Dependencies).
 */
public final class Boot implements ModSource {

    /** What the launch decided, for {@link Loader#beforeStartGame}. */
    record Result(List<ModInfo> all, List<ModInfo> enabled, List<BootMod> boot) {}

    private static volatile Result result;

    @Override
    public List<BootMod> discover(File gameDir) {
        Set<String> disabled = DisabledMods.read(new File(gameDir, "config/steinloader.json"));
        File dir = new File(gameDir, "mods");
        dir.mkdirs();
        List<ModInfo> all = new ArrayList<>();
        List<ModInfo> enabled = ModDiscovery.scanAndFilter(dir, all, disabled, LoaderVersion.get());
        enabled = Dependencies.resolve(enabled, all);
        List<URL> urls = ModDiscovery.urls(enabled, gameDir);
        List<BootMod> boot = new ArrayList<>();
        for (int i = 0; i < enabled.size(); i++) {
            ModInfo m = enabled.get(i);
            BootMod b =
                    new BootMod(
                            m.id,
                            urls.get(i),
                            m.mixins,
                            m.priority,
                            new ArrayList<>(m.depends.keySet()));
            m.boot = b;
            boot.add(b);
        }
        result = new Result(all, enabled, Collections.unmodifiableList(boot));
        return boot;
    }

    /** The launch's decision, once (null when the game did not start through the launch). */
    static Result take() {
        Result r = result;
        result = null;
        return r;
    }
}
