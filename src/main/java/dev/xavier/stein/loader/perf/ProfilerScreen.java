/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import dev.xavier.stein.loader.api.Keys;
import dev.xavier.stein.loader.api.Lang;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.Profiler.Phase;
import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.Screens;
import dev.xavier.stein.loader.api.Theme;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Mouse;

import java.util.List;

/**
 * The Profiler screen: every mod's cost per frame in a sortable table (click a column), a mod's
 * cost by kind of event (click its row), and the game's and the Bridge's phases of the frame on the
 * second tab. It does not pause the game, so the numbers are the game's while it plays.
 */
final class ProfilerScreen extends GuiScreen {

    private static final int TAB = 1;
    private static final int REFRESH = 2;
    private static final int PAUSE = 3;
    private static final int EXPORT = 4;
    private static final int DONE = 5;

    private static final int MARGIN = 10;
    private static final int HEADER_Y = 46;
    private static final int ROW_H = 11;
    private static final int MIN_NAME_W = 90;
    private static final int MAX_COL_W = 52;
    private static final int DETAIL_H = 26;
    private static final int ZONE_H = 9;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int ROW_SELECTED = 0x40FFFFFF;
    private static final int ROW_HOVER = 0x20FFFFFF;
    private static final int HEADER_BG = 0x60000000;
    private static final int BAR = 0x807C4DFF;

    /** Above this many ms per frame a mod is drawn in red, above the second in yellow. */
    private static final double HEAVY_MS = 1.0;

    private static final double NOTABLE_MS = 0.25;

    private final Performance mod;
    private final Object parent;
    private final ModTable table = new ModTable();

    /** The snapshot on screen: the newest one, or the one kept while paused. */
    private Profiler.Snapshot shown;

    private boolean paused;
    private boolean gameTab = DebugRun.GAME_TAB;
    private String selected;
    private int scroll;
    private String message = "";

    /** Mouse position of the last frame, for the hover and the clicks. */
    private int mouseX;

    private int mouseY;

    private final Runnable texts = this::drawTexts;

    /** The context lines, built once per snapshot. */
    private Profiler.Snapshot contextOf;

    private String context1 = "";
    private String context2 = "";

    /** The game's phases in tree order, built once per snapshot. */
    private Profiler.Snapshot zonesOf;

    private List<ZoneTree.Entry> zones = List.of();

    ProfilerScreen(Performance mod, Object parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int w = Math.min(80, (width - 2 * MARGIN - 4 * 4) / 5);
        int x = width / 2 - (5 * w + 4 * 4) / 2;
        int y = height - 26;
        buttonList.add(new GuiButton(TAB, x, y, w, 20, tabLabel()));
        buttonList.add(new GuiButton(REFRESH, x + (w + 4), y, w, 20, refreshLabel()));
        buttonList.add(new GuiButton(PAUSE, x + 2 * (w + 4), y, w, 20, pauseLabel()));
        buttonList.add(
                new GuiButton(EXPORT, x + 3 * (w + 4), y, w, 20, Lang.tr("steinprofiler.export")));
        buttonList.add(new GuiButton(DONE, x + 4 * (w + 4), y, w, 20, Lang.tr("gui.done")));
        mod.update();
    }

    private String tabLabel() {
        return Lang.tr(gameTab ? "steinprofiler.tab.mods" : "steinprofiler.tab.game");
    }

    private String refreshLabel() {
        return Lang.tr(
                "steinprofiler.refresh",
                Lang.tr("steinprofiler.seconds", Numbers.seconds(mod.config().refreshMs())));
    }

    private String pauseLabel() {
        return Lang.tr(paused ? "steinprofiler.resume" : "steinprofiler.pause");
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false; // the numbers are worth something only while the game runs
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        switch (b.id) {
            case TAB -> {
                gameTab = !gameTab;
                scroll = 0;
                b.displayString = tabLabel();
            }
            case REFRESH -> {
                PerfConfig c = mod.config();
                c.refresh = (c.refresh + 1) % PerfConfig.REFRESH_MS.length;
                mod.save();
                mod.update();
                b.displayString = refreshLabel();
            }
            case PAUSE -> {
                paused = !paused;
                b.displayString = pauseLabel();
            }
            case EXPORT -> {
                if (shown != null) {
                    message = mod.export(shown);
                }
            }
            case DONE -> Screens.open(parent);
            default -> {}
        }
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (key == Keys.KEY_ESCAPE) {
            Screens.open(parent);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scroll = Math.max(0, scroll + (wheel > 0 ? -1 : 1));
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        super.mouseClicked(x, y, button);
        if (button != 0 || gameTab || shown == null) {
            return;
        }
        int column = columnAt(x);
        if (y >= HEADER_Y && y < HEADER_Y + ROW_H && column >= 0) {
            mod.config().sort = column;
            mod.save();
            return;
        }
        int row = rowAt(y);
        List<ModTable.Row> rows = table.rows(shown, mod.config().sort);
        if (row >= 0 && row < rows.size()) {
            String id = rows.get(row).cost.id;
            selected = id.equals(selected) ? null : id;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (!paused) {
            Profiler.Snapshot s = Profiler.snapshot();
            if (s != null) {
                shown = s;
            }
        }
        drawDefaultBackground();
        Render.gameFont(texts);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawTexts() {
        centered(Lang.tr("steinprofiler.title"), 8, WHITE);
        if (shown == null) {
            centered(Lang.tr("steinprofiler.waiting"), height / 2 - 10, Theme.MUTED);
            return;
        }
        drawContext(shown);
        if (gameTab) {
            drawZones(shown);
        } else {
            drawTable(shown);
        }
        String foot = message.isEmpty() ? Lang.tr("steinprofiler.cpuOnly") : message;
        centered(Render.trim(foot, width - 2 * MARGIN), height - 38, Theme.MUTED);
    }

    /** The frame on one line; the mods together, the Loader and the rest on the next. */
    private void drawContext(Profiler.Snapshot s) {
        if (s != contextOf) {
            contextOf = s;
            double mods = s.modsMs();
            double rest = Math.max(0, s.frameAvgMs - mods - s.loaderMs);
            context1 =
                    Lang.tr("steinprofiler.fps", Numbers.fps(s.frameAvgMs))
                            + "   "
                            + Lang.tr(
                                    "steinprofiler.frame",
                                    Numbers.ms(s.frameAvgMs),
                                    Numbers.ms(s.frameP99Ms));
            context2 =
                    Lang.tr(
                                    "steinprofiler.modsTotal",
                                    Numbers.ms(mods),
                                    Numbers.percent(s.frameAvgMs > 0 ? mods / s.frameAvgMs : 0))
                            + "   "
                            + Lang.tr("steinprofiler.loader", Numbers.ms(s.loaderMs))
                            + "   "
                            + Lang.tr("steinprofiler.rest", Numbers.ms(rest));
        }
        centered(Render.trim(context1, width - 2 * MARGIN), 20, Theme.INK);
        centered(Render.trim(context2, width - 2 * MARGIN), 30, Theme.INK);
    }

    // ---- the mods ----

    private int columnWidth() {
        return Math.max(30, Math.min(MAX_COL_W, (width - 2 * MARGIN - MIN_NAME_W) / 8));
    }

    private int nameWidth() {
        return width - 2 * MARGIN - 8 * columnWidth();
    }

    /** The right edge of a numeric column (the name column's left edge for 0). */
    private int columnRight(int c) {
        return c == ModTable.NAME ? MARGIN : MARGIN + nameWidth() + c * columnWidth();
    }

    private int columnAt(int x) {
        if (x < MARGIN || x >= width - MARGIN) {
            return -1;
        }
        int n = x - MARGIN - nameWidth();
        return n < 0 ? ModTable.NAME : Math.min(ModTable.COLUMNS - 1, 1 + n / columnWidth());
    }

    private int rowsTop() {
        return HEADER_Y + ROW_H + 1;
    }

    private int visibleRows() {
        return Math.max(1, (height - 44 - DETAIL_H - rowsTop()) / ROW_H);
    }

    /** The row under this y, counting the scroll, or -1. */
    private int rowAt(int y) {
        if (y < rowsTop()) {
            return -1;
        }
        int r = (y - rowsTop()) / ROW_H;
        return r < visibleRows() ? r + scroll : -1;
    }

    private void drawTable(Profiler.Snapshot s) {
        int sort = mod.config().sort;
        List<ModTable.Row> rows = table.rows(s, sort);
        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows()));
        Render.rect(MARGIN - 2, HEADER_Y - 2, width - 2 * MARGIN + 4, ROW_H, HEADER_BG);
        for (int c = 0; c < ModTable.COLUMNS; c++) {
            int color = c == sort ? Theme.GOLD : Theme.INK;
            cell(Lang.tr(ModTable.HEADERS[c]), c, HEADER_Y, color);
        }
        int visible = visibleRows();
        int hover = rowAt(mouseY);
        ModTable.Row detail = null;
        for (int i = 0; i < visible && i + scroll < rows.size(); i++) {
            ModTable.Row row = rows.get(i + scroll);
            int y = rowsTop() + i * ROW_H;
            boolean isSelected = row.cost.id.equals(selected);
            if (isSelected || hover == i + scroll) {
                Render.rect(
                        MARGIN - 2,
                        y - 1,
                        width - 2 * MARGIN + 4,
                        ROW_H,
                        isSelected ? ROW_SELECTED : ROW_HOVER);
            }
            int color =
                    row.avg >= HEAVY_MS ? Theme.DANGER : row.avg >= NOTABLE_MS ? Theme.WARN : WHITE;
            for (int c = 0; c < ModTable.COLUMNS; c++) {
                cell(row.cells[c], c, y, color);
            }
        }
        for (ModTable.Row row : rows) {
            if (row.cost.id.equals(selected)) {
                detail = row;
            }
        }
        if (rows.size() > visible) {
            String more =
                    Lang.tr(
                            "steinprofiler.more",
                            scroll + 1,
                            Math.min(rows.size(), scroll + visible),
                            rows.size());
            Render.text(more, width - MARGIN - Render.textWidth(more), 8, Theme.MUTED, false);
        }
        if (detail != null) {
            drawDetail(detail.cost);
        }
    }

    /** A cell: the name left-aligned and trimmed, the numbers right-aligned. */
    private void cell(String text, int c, int y, int color) {
        if (c == ModTable.NAME) {
            Render.text(Render.trim(text, nameWidth() - 4), MARGIN, y, color, true);
        } else {
            Render.text(text, columnRight(c) - Render.textWidth(text), y, color, true);
        }
    }

    /** The selected mod by kind of event: average and 99th percentile of each. */
    private void drawDetail(Profiler.ModCost m) {
        int top = height - 44 - DETAIL_H;
        Render.rect(MARGIN - 2, top - 2, width - 2 * MARGIN + 4, DETAIL_H, HEADER_BG);
        Phase[] phases = Phase.values();
        int perLine = 4;
        int w = (width - 2 * MARGIN) / perLine;
        for (int i = 0; i < phases.length; i++) {
            Phase p = phases[i];
            String text =
                    Lang.tr(
                            "steinprofiler.phaseValue",
                            Lang.tr("steinprofiler.phase." + p.name()),
                            Numbers.ms(m.avg(p)),
                            Numbers.ms(m.p99(p)));
            int x = MARGIN + (i % perLine) * w;
            int y = top + (i / perLine) * ROW_H;
            int color = m.avg(p) > 0 ? WHITE : Theme.FAINT;
            Render.text(Render.trim(text, w - 4), x, y, color, true);
        }
    }

    // ---- the game ----

    private void drawZones(Profiler.Snapshot s) {
        Render.text(Lang.tr("steinprofiler.gameTitle"), MARGIN, HEADER_Y - 6, Theme.INK, true);
        if (s.zones.isEmpty()) {
            centered(Lang.tr("steinprofiler.noZones"), height / 2 - 10, Theme.MUTED);
            return;
        }
        int top = HEADER_Y + 5;
        int perColumn = Math.max(1, (height - 44 - top) / ZONE_H);
        int columnW = (width - 2 * MARGIN - 10) / 2;
        int shownCount = 0;
        if (s != zonesOf) {
            zonesOf = s;
            zones = ZoneTree.of(s.zones);
        }
        for (ZoneTree.Entry e : zones) {
            Profiler.Zone z = e.zone();
            if (z.avgMs < 0.005) {
                continue;
            }
            int column = shownCount / perColumn;
            if (column > 1) {
                break;
            }
            int x = MARGIN + column * (columnW + 10);
            int y = top + (shownCount % perColumn) * ZONE_H;
            int depth = e.depth();
            float fill = s.frameAvgMs > 0 ? (float) Math.min(1, z.avgMs / s.frameAvgMs) : 0;
            Render.rect(x, y - 1, columnW * fill, ZONE_H - 1, BAR);
            Render.text(
                    Render.trim(zoneName(z.name), columnW - 40 - depth * 8),
                    x + depth * 8,
                    y,
                    depth == 0 ? WHITE : Theme.INK,
                    true);
            String v = Numbers.ms(z.avgMs);
            Render.text(v, x + columnW - Render.textWidth(v), y, WHITE, true);
            shownCount++;
        }
    }

    /** The zone's name in the player's language, or the Bridge's own name. */
    static String zoneName(String name) {
        String key = "steinprofiler.zone." + name;
        return Lang.has(key) ? Lang.tr(key) : name;
    }

    private void centered(String text, int y, int color) {
        Render.text(text, width / 2 - Render.textWidth(text) / 2, y, color, true);
    }
}
