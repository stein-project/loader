/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.loader.api.HudElement;
import dev.xavier.stein.loader.api.HudPlacement;
import dev.xavier.stein.loader.api.Lang;
import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Render;

import java.util.ArrayList;
import java.util.List;

/**
 * The HUD line with the costliest mods: "HUD 0.21 ms", one per line, the costliest first. Off by
 * default, like every mod element; while it is on, the Loader measures.
 *
 * <p>The text is built once per snapshot (once per refresh), so drawing it formats nothing.
 */
final class TopHud implements HudElement {

    static final String ID = "steinprofiler.top";

    private static final int LINE_H = 10;

    private final Performance mod;

    /** What the lines were built from: a change in any of them rebuilds them. */
    private Profiler.Snapshot built;

    private int builtCount = -1;
    private boolean builtP99;
    private String builtLanguage = "";

    private final List<String> lines = new ArrayList<>();
    private int width;

    TopHud(Performance mod) {
        this.mod = mod;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String name() {
        return Lang.tr("steinprofiler.hud.name");
    }

    @Override
    public boolean layout(boolean preview, float partialTicks) {
        PerfConfig c = mod.config();
        Profiler.Snapshot s = Profiler.snapshot();
        if (s == null && !preview) {
            return false;
        }
        String language = Lang.language();
        if (s != built
                || c.hudCount != builtCount
                || c.hudP99 != builtP99
                || !language.equals(builtLanguage)) {
            built = s;
            builtCount = c.hudCount;
            builtP99 = c.hudP99;
            builtLanguage = language;
            build(s, c);
        }
        return !lines.isEmpty();
    }

    private void build(Profiler.Snapshot s, PerfConfig c) {
        lines.clear();
        if (s == null) {
            // the editor's preview before any measurement
            lines.add(line("HUD", 0.21, 0.40, c.hudP99));
            lines.add(line("Sprint", 0.03, 0.05, c.hudP99));
        } else {
            List<Profiler.ModCost> sorted = new ArrayList<>(s.mods);
            sorted.sort((a, b) -> Double.compare(b.totalAvgMs, a.totalAvgMs));
            for (int i = 0; i < Math.min(c.hudCount, sorted.size()); i++) {
                Profiler.ModCost m = sorted.get(i);
                lines.add(line(m.name, m.totalAvgMs, m.totalP99Ms, c.hudP99));
            }
        }
        width = 0;
        for (String l : lines) {
            width = Math.max(width, Render.textWidth(l));
        }
    }

    private static String line(String name, double avg, double p99, boolean withP99) {
        return withP99
                ? Lang.tr("steinprofiler.hud.lineP99", name, Numbers.ms(avg), Numbers.ms(p99))
                : Lang.tr("steinprofiler.hud.line", name, Numbers.ms(avg));
    }

    @Override
    public int width() {
        return width + 2;
    }

    @Override
    public int height() {
        return lines.size() * LINE_H + 2;
    }

    @Override
    public void draw(boolean alignRight, float partialTicks) {
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            float x = alignRight ? width + 1 - Render.textWidth(l) : 1;
            Render.text(l, x, 2 + i * LINE_H, 0xFFFFFFFF, true);
        }
    }

    @Override
    public HudPlacement defaultPlacement() {
        // Top right, below where the game's potion icons start: out of the crosshair's way.
        return new HudPlacement(2, 0, -2, 30, 1.0F, true, false);
    }

    @Override
    public float defaultBackground() {
        return 0.4F;
    }

    @Override
    public void options(List<Option> out) {
        PerfConfig c = mod.config();
        String[] counts = {"1", "2", "3", "4", "5"};
        out.add(
                Option.cycle(
                        Lang.tr("steinprofiler.hud.count"),
                        counts,
                        () -> c.hudCount - 1,
                        v -> c.hudCount = v + 1));
        out.add(Option.toggle(Lang.tr("steinprofiler.hud.p99"), () -> c.hudP99, v -> c.hudP99 = v));
    }

    @Override
    public void restoreOptions() {
        PerfConfig c = mod.config();
        PerfConfig d = new PerfConfig();
        c.hudCount = d.hudCount;
        c.hudP99 = d.hudP99;
    }

    @Override
    public void optionsChanged() {
        mod.save();
    }
}
