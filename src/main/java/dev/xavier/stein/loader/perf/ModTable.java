/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Profiler.Phase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Profiler screen's table: one row per mod, its cells already formatted, sorted by a column.
 * Rebuilt only when a new snapshot arrives or the sort changes, so drawing a frame formats nothing.
 */
final class ModTable {

    static final int NAME = 0;
    static final int AVG = 1;
    static final int P99 = 2;
    static final int SHARE = 3;
    static final int TICK = 4;
    static final int HUD = 5;
    static final int WORLD = 6;
    static final int OTHER = 7;
    static final int DRAWS = 8;
    static final int COLUMNS = 9;

    /** The column headers' lang keys. */
    static final String[] HEADERS = {
        "steinprofiler.col.mod",
        "steinprofiler.col.avg",
        "steinprofiler.col.p99",
        "steinprofiler.col.share",
        "steinprofiler.col.tick",
        "steinprofiler.col.hud",
        "steinprofiler.col.world",
        "steinprofiler.col.other",
        "steinprofiler.col.draws"
    };

    /** One mod's row. */
    static final class Row {
        final Profiler.ModCost cost;
        final String[] cells = new String[COLUMNS];

        /** The average that colors the row (ms per frame). */
        final double avg;

        Row(Profiler.ModCost cost, double frameMs) {
            this.cost = cost;
            this.avg = cost.totalAvgMs;
            cells[NAME] = cost.name;
            for (int c = AVG; c < COLUMNS; c++) {
                double v = value(cost, c, frameMs);
                cells[c] =
                        c == SHARE
                                ? Numbers.percent(v)
                                : c == DRAWS ? Numbers.count(v) : Numbers.ms(v);
            }
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private Profiler.Snapshot built;
    private int builtSort = -1;

    /** The rows of this snapshot in this sort (the same list until either changes). */
    List<Row> rows(Profiler.Snapshot s, int sort) {
        if (s != built || sort != builtSort) {
            built = s;
            builtSort = sort;
            rows.clear();
            if (s != null) {
                for (Profiler.ModCost m : s.mods) {
                    rows.add(new Row(m, s.frameAvgMs));
                }
                rows.sort(order(sort, s.frameAvgMs));
            }
        }
        return rows;
    }

    /** Names A to Z; every number with the largest first. */
    static Comparator<Row> order(int sort, double frameMs) {
        if (sort == NAME) {
            return Comparator.comparing(r -> r.cost.name, String.CASE_INSENSITIVE_ORDER);
        }
        return (a, b) -> Double.compare(value(b.cost, sort, frameMs), value(a.cost, sort, frameMs));
    }

    /** A numeric column's value for a mod. */
    static double value(Profiler.ModCost m, int column, double frameMs) {
        return switch (column) {
            case AVG -> m.totalAvgMs;
            case P99 -> m.totalP99Ms;
            case SHARE -> frameMs > 0 ? m.totalAvgMs / frameMs : 0;
            case TICK -> m.avg(Phase.TICK);
            case HUD -> m.avg(Phase.HUD) + m.avg(Phase.HUD_ELEMENTS);
            case WORLD -> m.avg(Phase.WORLD);
            case OTHER ->
                    m.avg(Phase.SCREEN)
                            + m.avg(Phase.INPUT)
                            + m.avg(Phase.EVENTS)
                            + m.avg(Phase.HOOKS);
            case DRAWS -> m.drawsPerFrame;
            default -> 0;
        };
    }
}
