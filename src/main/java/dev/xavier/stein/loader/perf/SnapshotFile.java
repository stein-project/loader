/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.loader.api.Mods;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Profiler.Phase;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A snapshot as a plain text file in logs/ ({@code steinprofiler-<date>.txt}), to attach to a bug
 * report. Written in English with fixed column names, like the game's other logs, so whoever reads
 * it does not need the player's language.
 */
final class SnapshotFile {

    private SnapshotFile() {}

    /** Writes the snapshot into {@code dir} and returns the file. */
    static File write(File dir, Profiler.Snapshot s) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        Date when = new Date(s.closedAt);
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS", Locale.ROOT).format(when);
        File f = new File(dir, "steinprofiler-" + stamp + ".txt");
        Files.write(f.toPath(), lines(s, when), StandardCharsets.UTF_8);
        return f;
    }

    static List<String> lines(Profiler.Snapshot s, Date when) {
        List<String> out = new ArrayList<>();
        double mods = s.modsMs();
        out.add("Stein Profiler snapshot");
        out.add(
                "Taken "
                        + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(when)
                        + ", window "
                        + String.format(Locale.ROOT, "%.2f", s.seconds)
                        + " s, "
                        + s.frames
                        + " frames");
        out.add("Java " + System.getProperty("java.version"));
        out.add(
                "Frame: avg "
                        + Numbers.ms(s.frameAvgMs)
                        + " ms, p99 "
                        + Numbers.ms(s.frameP99Ms)
                        + " ms ("
                        + Numbers.fps(s.frameAvgMs)
                        + " fps)");
        out.add(
                "Mods: "
                        + Numbers.ms(mods)
                        + " ms ("
                        + Numbers.percent(s.frameAvgMs > 0 ? mods / s.frameAvgMs : 0)
                        + " of the frame), Loader: "
                        + Numbers.ms(s.loaderMs)
                        + " ms, game and Bridge: "
                        + Numbers.ms(Math.max(0, s.frameAvgMs - mods - s.loaderMs))
                        + " ms");
        out.add("CPU time on the game thread, ms per frame (avg / p99).");
        out.add("");
        out.add(modHeader());
        List<Profiler.ModCost> sorted = new ArrayList<>(s.mods);
        sorted.sort((a, b) -> Double.compare(b.totalAvgMs, a.totalAvgMs));
        for (Profiler.ModCost m : sorted) {
            out.add(modLine(m, s.frameAvgMs));
        }
        if (!s.zones.isEmpty()) {
            out.add("");
            out.add("Game and Bridge phases, ms per frame (indented: part of the line above):");
            for (ZoneTree.Entry e : ZoneTree.of(s.zones)) {
                out.add(
                        String.format(
                                Locale.ROOT,
                                "%-30s %8s",
                                "  ".repeat(e.depth()) + e.zone().name,
                                Numbers.ms(e.zone().avgMs)));
            }
        }
        return out;
    }

    private static String modHeader() {
        StringBuilder b =
                new StringBuilder(
                        String.format(
                                Locale.ROOT,
                                "%-24s %-10s %15s %7s",
                                "mod",
                                "version",
                                "total",
                                "frame"));
        for (Phase p : Phase.values()) {
            b.append(String.format(Locale.ROOT, " %15s", p.name().toLowerCase(Locale.ROOT)));
        }
        return b.append(String.format(Locale.ROOT, " %8s %9s", "draws", "vertices")).toString();
    }

    private static String modLine(Profiler.ModCost m, double frameMs) {
        StringBuilder b =
                new StringBuilder(
                        String.format(
                                Locale.ROOT,
                                "%-24s %-10s %15s %7s",
                                m.name + " (" + m.id + ")",
                                version(m.id),
                                pair(m.totalAvgMs, m.totalP99Ms),
                                Numbers.percent(frameMs > 0 ? m.totalAvgMs / frameMs : 0)));
        for (Phase p : Phase.values()) {
            b.append(String.format(Locale.ROOT, " %15s", pair(m.avg(p), m.p99(p))));
        }
        return b.append(
                        String.format(
                                Locale.ROOT,
                                " %8s %9s",
                                Numbers.count(m.drawsPerFrame),
                                Numbers.count(m.verticesPerFrame)))
                .toString();
    }

    private static String pair(double avg, double p99) {
        return Numbers.ms(avg) + " / " + Numbers.ms(p99);
    }

    private static String version(String id) {
        String v = Mods.version(id);
        return v == null ? "-" : v;
    }
}
