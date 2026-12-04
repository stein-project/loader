/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Profiler.Phase;
import dev.xavier.stein.loader.api.Screens;

import java.util.Locale;

/**
 * Test switches for runs without anyone at the keyboard (the window minimized):
 *
 * <ul>
 *   <li>{@code -Dsteinprofiler.debugLog=true}: measures all the time and logs every snapshot;
 *   <li>{@code -Dsteinprofiler.debugOpenAtSec=N}: opens the screen N seconds after the start;
 *   <li>{@code -Dsteinprofiler.debugExportAtSec=N}: exports a snapshot N seconds after the start;
 *   <li>{@code -Dsteinprofiler.debugGameTab=true}: the screen opens on the game's tab.
 * </ul>
 */
final class DebugRun {

    private static final boolean LOG = Boolean.getBoolean("steinprofiler.debugLog");
    private static final int OPEN_AT = Integer.getInteger("steinprofiler.debugOpenAtSec", -1);

    /** The screen opens on the game's tab. */
    static final boolean GAME_TAB = Boolean.getBoolean("steinprofiler.debugGameTab");

    private static final int EXPORT_AT = Integer.getInteger("steinprofiler.debugExportAtSec", -1);

    private final Performance mod;
    private final long start = System.nanoTime();
    private boolean opened;
    private boolean exported;
    private Profiler.Snapshot logged;

    private DebugRun(Performance mod) {
        this.mod = mod;
    }

    /** The run, or null when no switch is on. */
    static DebugRun create(Performance mod) {
        return LOG || OPEN_AT >= 0 || EXPORT_AT >= 0 ? new DebugRun(mod) : null;
    }

    boolean measures() {
        return LOG || EXPORT_AT >= 0;
    }

    void tick() {
        long sec = (System.nanoTime() - start) / 1_000_000_000L;
        if (OPEN_AT >= 0 && !opened && sec >= OPEN_AT) {
            opened = true;
            mod.open(Screens.current());
        }
        Profiler.Snapshot s = Profiler.snapshot();
        if (EXPORT_AT >= 0 && !exported && sec >= EXPORT_AT && s != null) {
            exported = true;
            mod.export(s);
        }
        if (LOG && s != null && s != logged) {
            logged = s;
            Log.info("loader", "Performance " + describe(s));
        }
    }

    private static String describe(Profiler.Snapshot s) {
        StringBuilder b =
                new StringBuilder(
                        String.format(
                                Locale.ROOT,
                                "snapshot %d frames: frame %.3f ms (p99 %.3f), mods %.3f ms, loader"
                                        + " %.3f ms |",
                                s.frames,
                                s.frameAvgMs,
                                s.frameP99Ms,
                                s.modsMs(),
                                s.loaderMs));
        for (Profiler.ModCost m : s.mods) {
            b.append(String.format(Locale.ROOT, " %s %.3f/%.3f", m.id, m.totalAvgMs, m.totalP99Ms));
            for (Phase p : Phase.values()) {
                if (m.avg(p) >= 0.0005) {
                    b.append(
                            String.format(
                                    Locale.ROOT,
                                    " %s=%.3f",
                                    p.name().toLowerCase(Locale.ROOT),
                                    m.avg(p)));
                }
            }
            b.append(String.format(Locale.ROOT, " draws=%.1f;", m.drawsPerFrame));
        }
        return b.toString();
    }
}
