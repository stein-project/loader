/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.draw.LoaderDraw;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.IResourcePack;

import java.io.File;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the mods in the mods folder, decides which ones may run and starts them in a class loader
 * of their own, joining the assets of those that bring some to the game's resource packs.
 */
final class ModLoading {

    /** What starting the enabled mods produced. */
    record Loaded(List<SteinMod> instances, List<ModInfo> owners, List<File> packs) {}

    private ModLoading() {}

    /**
     * Creates the class loader and one instance of every entry of each enabled mod. A mod that
     * cannot start is marked FAILED and left out; {@code enabled} must already be in dependency
     * order.
     */
    static Loaded instantiate(List<ModInfo> enabled, List<ModInfo> all) {
        return instantiate(enabled, all, classLoader(enabled));
    }

    /**
     * Like {@link #instantiate(List, List)}, with the mods' classes already in {@code cl} (the
     * game's class loader, where the launch put them).
     */
    static Loaded instantiate(List<ModInfo> enabled, List<ModInfo> all, ClassLoader cl) {
        List<SteinMod> instances = new ArrayList<>();
        List<ModInfo> owners =
                new ArrayList<>(); // the owner of each instance, for per-mod timing (ModTimes)
        List<File> packs = new ArrayList<>();
        File self = ownLocation();
        if (self != null) {
            packs.add(self);
        }
        for (ModInfo m : enabled) {
            try {
                if (m.entries.isEmpty()) {
                    m.fail("steinloader.fail.noentry");
                    Log.info("loader", m.id + " failed to load: no entry in steinmod.json");
                    continue;
                }
                String missing = unloadedDependency(m, all);
                if (missing != null) {
                    // The dependency started earlier (the order follows the dependencies) and
                    // failed: this one cannot run without it.
                    m.fail("steinloader.fail.dependency", missing);
                    Log.info(
                            "loader",
                            m.id
                                    + " failed to load: depends on "
                                    + missing
                                    + ", which did not load");
                    continue;
                }
                for (String e : m.entries) {
                    // What the constructor registers (listeners, drawing) is this instance's.
                    Owners.constructing(instances.size() + m.instances.size(), m, e);
                    try {
                        m.instances.add(
                                (SteinMod)
                                        Class.forName(e, true, cl)
                                                .getDeclaredConstructor()
                                                .newInstance());
                    } finally {
                        Owners.constructed();
                    }
                }
                m.state = ModInfo.State.LOADED;
                for (Object o : m.instances) {
                    instances.add((SteinMod) o);
                }
                for (int k = 0; k < m.instances.size(); k++) {
                    owners.add(m);
                }
                if (m.assets) {
                    packs.add(m.file);
                }
                Log.info(
                        "loader",
                        "loaded: " + m.id + " " + m.version + " (" + m.file.getName() + ")");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                m.instances.clear();
                forget(m, instances.size());
                m.state = ModInfo.State.FAILED;
                m.error = e.toString();
                Log.error("loader", m.id + " failed to load", e);
            }
        }
        return new Loaded(instances, owners, packs);
    }

    /**
     * A mod that failed while starting: what its constructors registered goes away, and its
     * instance indexes go to the next mod.
     */
    private static void forget(ModInfo m, int firstIndex) {
        try {
            EventBus.get().removeOwner(m.id);
            LoaderDraw.removeOwner(m.id);
            BlockMarks.removed(m.id);
        } catch (RuntimeException | LinkageError e) {
            Log.error("loader", "cleaning up after " + m.id, e);
        }
        Owners.dropFrom(firstIndex);
    }

    /** The first dependency of the mod that is not in the LOADED state, or null if all are. */
    private static String unloadedDependency(ModInfo m, List<ModInfo> all) {
        for (String dep : m.depends.keySet()) {
            ModInfo d = byId(all, dep);
            if (d == null || d.state != ModInfo.State.LOADED) {
                return dep;
            }
        }
        return null;
    }

    /** The mod in the list with this id (the first, if repeated), or null. */
    static ModInfo byId(List<ModInfo> all, String id) {
        for (ModInfo m : all) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    /**
     * The mods' class loader, without the launch: a child of the Loader's. Whoever cannot get in
     * (adapting to the bridge failed) leaves the list, as FAILED.
     */
    private static ClassLoader classLoader(List<ModInfo> mods) {
        List<URL> urls = ModDiscovery.urls(mods, Minecraft.getMinecraft().mcDataDir);
        return new URLClassLoader(
                "steinloader-mods", urls.toArray(new URL[0]), Loader.class.getClassLoader());
    }

    /**
     * The jar (or directory) of the Loader itself: it carries the textures and the menu
     * translations.
     */
    private static File ownLocation() {
        try {
            return new File(
                    Loader.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException | RuntimeException e) {
            Log.info("loader", "Loader resources unavailable: " + e);
            return null;
        }
    }

    /**
     * They join the default packs (Minecraft.defaultResourcePacks) before the first resource load.
     */
    @SuppressWarnings("unchecked")
    static void addResourcePacks(List<File> files) {
        try {
            List<IResourcePack> packs = Minecraft.getMinecraft().defaultResourcePacks;
            for (File file : files) {
                packs.add(
                        file.isDirectory()
                                ? new FolderResourcePack(file)
                                : new FileResourcePack(file));
            }
        } catch (RuntimeException | LinkageError e) {
            Log.info("loader", "mod resource packs: " + e);
        }
    }
}
