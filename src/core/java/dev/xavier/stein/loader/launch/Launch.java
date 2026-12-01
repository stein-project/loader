/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.launch;

import dev.xavier.stein.loader.mixin.MixinSetup;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Stein Loader's part of the game launch (D8), called by the Bridge's entry point ({@code
 * dev.xavier.stein.bridge.launch.Main}) before any game class loads:
 *
 * <ol>
 *   <li>{@link #classLoader}: the game's class loader ({@link GameClassLoader}) over the class path
 *       the launcher gave;
 *   <li>the Bridge starts its session log inside that loader;
 *   <li>{@link #beforeGame}: the Loader decides which mods are enabled ({@link ModSource}), their
 *       jars join the loader, and Mixin starts with their mixins ({@link MixinSetup});
 *   <li>the Bridge calls the game's {@code main} through the loader.
 * </ol>
 *
 * <p>Order: the Bridge adapted the game at install time, the mixins apply over that, then the game
 * runs (D7). This class and the rest of the launch run in the application class loader and only
 * touch the JDK, Mixin and ASM.
 */
public final class Launch {

    private static GameClassLoader loader;

    private static volatile List<BootMod> mods = Collections.emptyList();

    private static long started;

    private Launch() {}

    /** The game's class loader over the launcher's class path. */
    public static ClassLoader classLoader(String[] args) {
        started = System.nanoTime();
        loader = new GameClassLoader(classPath(), Launch.class.getClassLoader());
        return loader;
    }

    /** Mods and mixins, before the game's main class loads. */
    public static void beforeGame(String[] args) {
        long t0 = System.nanoTime();
        File gameDir = gameDir(args);
        try {
            ModSource source =
                    (ModSource)
                            Class.forName("dev.xavier.stein.loader.Boot", true, loader)
                                    .getDeclaredConstructor()
                                    .newInstance();
            mods = Collections.unmodifiableList(new ArrayList<>(source.discover(gameDir)));
        } catch (Exception | Error e) {
            System.out.println("[loader] the mods could not be read before the game: " + e);
            e.printStackTrace(System.out);
            mods = Collections.emptyList();
        }
        long t1 = System.nanoTime();
        MixinSetup setup = new MixinSetup(loader, mods);
        setup.check(); // catches everything itself: a mod's broken files never stop the game
        for (BootMod m : mods) {
            if (!m.failed()) {
                loader.addJar(m.jar);
            }
        }
        int withMixins = 0;
        try {
            setup.start();
            for (BootMod m : mods) {
                withMixins += m.index >= 0 ? 1 : 0;
            }
        } catch (Exception | Error e) {
            // Without Mixin the game still starts; the mods that needed it are marked failed.
            System.out.println("[loader] Mixin did not start: " + e);
            e.printStackTrace(System.out);
            loader.transformer(null);
            for (BootMod m : mods) {
                if (!m.mixins.isEmpty() && !m.failed()) {
                    m.fail("steinloader.fail.mixin", "Mixin", String.valueOf(e));
                }
            }
        }
        long t2 = System.nanoTime();
        System.out.println(
                "[loader] launch: "
                        + mods.size()
                        + " mod(s), "
                        + withMixins
                        + " with mixins; class loader "
                        + (t0 - started) / 1_000_000
                        + " ms, mods "
                        + (t1 - t0) / 1_000_000
                        + " ms, mixins "
                        + (t2 - t1) / 1_000_000
                        + " ms ("
                        + loader.defined()
                        + " classes before the game)");
    }

    /** The mods the launch prepared, in start order; empty without the launch. */
    public static List<BootMod> mods() {
        return mods;
    }

    /** Did the game start through the launch (the mods are already in the game's loader)? */
    public static boolean active() {
        return loader != null;
    }

    private static URL[] classPath() {
        List<URL> urls = new ArrayList<>();
        for (String p : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (p.isEmpty()) {
                continue;
            }
            try {
                urls.add(new File(p).toURI().toURL());
            } catch (MalformedURLException e) {
                System.out.println("[loader] class path entry skipped: " + p);
            }
        }
        return urls.toArray(new URL[0]);
    }

    /** {@code --gameDir} of the game's arguments, or the working directory, as the game does. */
    static File gameDir(String[] args) {
        for (int i = 0; i + 1 < args.length; i++) {
            if ("--gameDir".equals(args[i])) {
                return new File(args[i + 1]);
            }
        }
        return new File(".");
    }
}
