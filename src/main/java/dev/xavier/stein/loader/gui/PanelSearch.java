/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.gui;

import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;
import dev.xavier.stein.loader.api.spi.PanelEntry;
import dev.xavier.stein.loader.api.spi.PanelState;
import dev.xavier.stein.ui.Draw2D;
import dev.xavier.stein.ui.Icons;
import dev.xavier.stein.ui.KeyCodes;
import dev.xavier.stein.ui.Theme;
import dev.xavier.stein.ui.Ui;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatAllowedCharacters;

import org.lwjgl.input.Keyboard;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The Panel's search: a field in the header that turns the content into the options of every mod
 * that match what was typed, grouped by mod and section, each working right there.
 *
 * <p>With many mods, finding one option meant opening page after page. A match is every word of the
 * query in the mod's name, the section's title or the option's name, ignoring case, accents and
 * color codes. The results are a page of their own built from the same options, so a switch, a
 * slider or a key changed in them is the mod's own; the title of a group takes the player to that
 * section of the mod's page.
 */
final class PanelSearch {

    /** The longest query kept. */
    private static final int MAX = 40;

    /** The field's height and its widest width. */
    static final int H = 16;

    private static final int MAX_W = 130;

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern COLORS = Pattern.compile("\u00a7.");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    /** Where a group of the results came from: the page's index and its section (or null). */
    record Origin(int page, String section) {}

    private String query = "";
    private boolean focused;
    private Page results;
    private final Map<String, Origin> origins = new HashMap<>();
    private final Set<String> sections = new LinkedHashSet<>();

    /** The field's place in the last frame: left, top, width (0 when not drawn). */
    private int fx;

    private int fy;
    private int fw;

    /** Is a query typed (the content shows the results)? */
    boolean active() {
        return !query.isEmpty();
    }

    boolean isFocused() {
        return focused;
    }

    void focus(boolean on) {
        focused = on;
    }

    /** The results as a page; null when no query is typed. */
    Page results() {
        return results;
    }

    /** The titles of the results' groups, all of them open. */
    Set<String> sections() {
        return sections;
    }

    /** Where the group titled {@code section} came from, or null. */
    Origin origin(String section) {
        return origins.get(section);
    }

    /** Empties the field and gives the content back to the chosen page. */
    void clear() {
        query = "";
        results = null;
        origins.clear();
        sections.clear();
    }

    /**
     * A key while the field has the focus: typing, Backspace (with Ctrl, the whole query), Ctrl+V,
     * Enter leaves the field. True when the query changed, so the screen rebuilds what depends on
     * it.
     */
    boolean key(char c, int key, List<Page> pages) {
        String before = query;
        if (key == Keyboard.KEY_RETURN || key == KeyCodes.NUMPADENTER) {
            focused = false;
        } else if (key == KeyCodes.BACK) {
            query =
                    GuiScreen.isCtrlKeyDown() || query.isEmpty()
                            ? ""
                            : query.substring(0, query.length() - 1);
        } else if (GuiScreen.isKeyComboCtrlV(key)) {
            StringBuilder ok = new StringBuilder(query);
            for (char ch : GuiScreen.getClipboardString().toCharArray()) {
                if (ChatAllowedCharacters.isAllowedCharacter(ch) && ok.length() < MAX) {
                    ok.append(ch);
                }
            }
            query = ok.toString();
        } else if (ChatAllowedCharacters.isAllowedCharacter(c) && query.length() < MAX) {
            query += c;
        }
        if (query.equals(before)) {
            return false;
        }
        rebuild(pages);
        return true;
    }

    private void rebuild(List<Page> pages) {
        origins.clear();
        sections.clear();
        String q = normalize(query).trim();
        if (q.isEmpty()) {
            results = null;
            query = "";
            return;
        }
        String[] words = SPACES.split(q);
        results = new Page(I18n.format("steinloader.panel.search.results"));
        for (int p = 0; p < pages.size(); p++) {
            Page page = pages.get(p);
            String title = PanelState.title(page);
            String section = null;
            String group = null;
            for (PanelEntry e : PanelState.entries(page)) {
                if (e.section != null) {
                    section = e.section;
                    group = null;
                    continue;
                }
                Option o = e.option;
                if (o == null || PanelState.isRestore(o) || !matches(words, title, section, o)) {
                    continue;
                }
                if (group == null) {
                    group = unique(section == null ? title : title + "  \u00b7  " + section);
                    results.section(group);
                    origins.put(group, new Origin(p, section));
                    sections.add(group);
                }
                results.option(o);
            }
        }
    }

    private String unique(String title) {
        String t = title;
        for (int n = 2; sections.contains(t); n++) {
            t = title + " (" + n + ")";
        }
        return t;
    }

    private static boolean matches(String[] words, String title, String section, Option o) {
        String text = normalize(title + " " + (section == null ? "" : section) + " " + o.label);
        for (String w : words) {
            if (!text.contains(w)) {
                return false;
            }
        }
        return true;
    }

    /** Lower case, without accents or color codes: "Ação" and "acao" are the same word. */
    static String normalize(String s) {
        String plain = COLORS.matcher(s == null ? "" : s).replaceAll("");
        String bare =
                MARKS.matcher(Normalizer.normalize(plain, Normalizer.Form.NFD)).replaceAll("");
        return bare.toLowerCase(Locale.ROOT);
    }

    /** The field's width for a header {@code cardW} wide. */
    static int width(int cardW) {
        return Math.max(60, Math.min(MAX_W, cardW / 3));
    }

    /**
     * The field, right-aligned at {@code right}: a magnifier, the query or the hint, the caret
     * while focused, and an x that empties it.
     */
    void draw(int right, int y, int w, int mx, int my, float p) {
        fx = right - w;
        fy = y;
        fw = w;
        boolean hover = over(mx, my);
        Draw2D.rect(fx, fy, fw, H, Ui.alpha(Theme.BG_SUNKEN, p));
        int line = focused ? Theme.ACCENT : hover ? Theme.MUTED : Theme.RULE_STRONG;
        Ui.frame(fx, fy, fw, H, Ui.alpha(line, p));
        Icons.draw("search", fx + 9, fy + H / 2.0F, 9.0F, Ui.alpha(Theme.MUTED, p));
        int tx = fx + 17;
        int inner = fw - 17 - (query.isEmpty() ? 4 : 14);
        if (query.isEmpty() && !focused) {
            Ui.text(
                    Ui.trim(I18n.format("steinloader.panel.search"), inner),
                    tx,
                    fy + 4,
                    Ui.alpha(Theme.FAINT, p));
            return;
        }
        String shown = query;
        while (!shown.isEmpty() && Ui.width(shown) > inner) {
            shown = shown.substring(1); // the end stays in view, where the typing is
        }
        Ui.text(shown, tx, fy + 4, Ui.alpha(Theme.INK, p));
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = tx + Ui.width(shown);
            Ui.rect(cx, fy + 3, cx + 1, fy + H - 3, Theme.INK);
        }
        if (!query.isEmpty()) {
            boolean overX = overClear(mx, my);
            Icons.close(fx + fw - 7, fy + H / 2.0F, 7.0F, overX ? Theme.INK : Theme.MUTED);
        }
    }

    /** Is the pointer on the field (as drawn in the last frame)? */
    boolean over(int mx, int my) {
        return fw > 0 && mx >= fx && mx < fx + fw && my >= fy && my < fy + H;
    }

    /** Is the pointer on the x that empties the field? */
    boolean overClear(int mx, int my) {
        return !query.isEmpty() && over(mx, my) && mx >= fx + fw - 14;
    }

    /** The message for a query that matches nothing. */
    String none() {
        return I18n.format("steinloader.panel.search.none", query);
    }
}
