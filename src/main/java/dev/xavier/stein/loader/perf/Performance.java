/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.Loader;
import dev.xavier.stein.loader.api.Chat;
import dev.xavier.stein.loader.api.Keys;
import dev.xavier.stein.loader.api.Lang;
import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Screens;
import dev.xavier.stein.loader.api.spi.Host;
import dev.xavier.stein.loader.hud.HudGrid;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;

import java.io.File;
import java.io.IOException;

/**
 * Stein's Performance page: what each mod costs per frame, from the Loader's per-mod measurement
 * ({@link Profiler}). It was the Profiler mod; now it is part of Stein, so it is always there, is
 * not in the list of mods and cannot be turned off by mistake.
 *
 * <p>The measurement runs only while something here shows it: the screen is open or the HUD line is
 * on. Otherwise the Loader measures nothing and this costs one check per tick.
 */
public final class Performance {

    /** The id the measurement is asked under (the Loader's own). */
    private static final String OWNER = "steinloader";

    private static KeyBinding openKey;

    /** Whether it is asking the Loader to measure (to ask only on a change). */
    private static boolean measuring;

    /** The window last given to the Loader, in ms. */
    private static int window;

    /** The -Dsteinprofiler.debug* run, or null (always, for players). */
    private static DebugRun debug;

    private static final Performance INSTANCE = new Performance();

    private Performance() {}

    /** In the Loader's GameStarted, with the HUD grid: the key, the HUD line, the test switches. */
    public static void start() {
        if (openKey != null) {
            return;
        }
        // The old mod's key name: whoever had chosen a key keeps it (options.txt).
        openKey =
                new KeyBinding(
                        "key.steinprofiler.open", Keys.KEY_NONE, "key.categories.steinloader");
        Keys.register(openKey);
        HudGrid.registerStein(new TopHud(INSTANCE));
        debug = DebugRun.create(INSTANCE);
    }

    /** Every tick, from the Loader. */
    public static void tick() {
        if (openKey == null) {
            return;
        }
        while (openKey.isPressed()) {
            if (!(Screens.current() instanceof ProfilerScreen)) {
                INSTANCE.open(Screens.current());
            }
        }
        INSTANCE.update();
        if (debug != null) {
            debug.tick();
        }
    }

    PerfConfig config() {
        return PerfConfig.INSTANCE;
    }

    void save() {
        Loader l = Loader.get();
        if (l != null) {
            l.saveConfig();
        }
    }

    /** Asks for the measurement while the screen or the HUD line needs it, and only then. */
    void update() {
        boolean need =
                Screens.current() instanceof ProfilerScreen
                        || HudGrid.isEnabled(TopHud.ID)
                        || debug != null && debug.measures();
        int ms = config().refreshMs();
        if (need && ms != window) {
            Profiler.window(ms);
            window = ms;
        }
        if (need != measuring) {
            Host.INSTANCE.profilerMeasure(OWNER, need);
            measuring = need;
        }
    }

    /** Opens the screen over this one (null: over the game). */
    void open(Object parent) {
        Screens.open(new ProfilerScreen(this, parent));
        update();
    }

    /**
     * Writes the snapshot to logs/ and says where in the chat (or why it could not).
     *
     * @return the same message, for the screen
     */
    String export(Profiler.Snapshot s) {
        File logs = new File(Minecraft.getMinecraft().mcDataDir, "logs");
        String message;
        try {
            File f = SnapshotFile.write(logs, s);
            message = Lang.tr("steinprofiler.exported", "logs/" + f.getName());
        } catch (IOException e) {
            Log.info("loader", "Performance: could not write the snapshot: " + e);
            message = Lang.tr("steinprofiler.exportFailed", String.valueOf(e.getMessage()));
        }
        Chat.print(message);
        return message;
    }

    /** The Performance page of the Panel: the screen, its key and the refresh rate. */
    public static Page page() {
        PerfConfig c = PerfConfig.INSTANCE;
        Page page = new Page(Lang.tr("steinloader.perf.title"));
        page.icon("gauge");
        page.section(Lang.tr("steinprofiler.title"));
        page.option(
                Option.screen(
                                Lang.tr("steinprofiler.page.open"),
                                parent -> new ProfilerScreen(INSTANCE, parent))
                        .describe(Lang.tr("steinloader.perf.describe")));
        page.option(
                Option.key(
                        Lang.tr("steinloader.perf.key"),
                        () -> openKey == null ? 0 : openKey.getKeyCode(),
                        k -> setKey(k)));
        page.option(
                Option.cycle(
                        Lang.tr("steinprofiler.page.refresh"),
                        refreshNames(),
                        () -> c.refresh,
                        v -> {
                            c.refresh = v;
                            INSTANCE.save();
                        }));
        page.restore(
                () -> {
                    c.refresh = new PerfConfig().refresh;
                    INSTANCE.save();
                    setKey(Keys.KEY_NONE);
                });
        return page;
    }

    private static void setKey(int code) {
        if (openKey == null) {
            return;
        }
        Host.INSTANCE.keySet(openKey, code);
    }

    /** "0.25 s", "1 s"...: one per refresh rate. */
    static String[] refreshNames() {
        String[] names = new String[PerfConfig.REFRESH_MS.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = Lang.tr("steinprofiler.seconds", Numbers.seconds(PerfConfig.REFRESH_MS[i]));
        }
        return names;
    }
}
