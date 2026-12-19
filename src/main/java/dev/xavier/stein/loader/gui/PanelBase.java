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
import dev.xavier.stein.ui.Theme;
import dev.xavier.stein.ui.Ui;
import dev.xavier.stein.ui.Widgets;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The state of the {@link PanelScreen}: sizes and colors, the chosen page and its open sections,
 * the card geometry and the rows drawn in the last frame, which the drawing ({@link PanelDrawing})
 * lays out and the input ({@link PanelScreen}) hit-tests.
 */
abstract class PanelBase extends GuiScreen {

    // ---- sizes (GUI pixels) ----
    static final int CARD_W = 440;
    static final int CARD_H = 300;
    static final int RAIL_W = 112;
    static final int HEAD_H = 30;
    static final int PAD = 10;

    /** How far a card's rows sit in from its edges ({@link OptionRows#BAND_INSET}). */
    static final int INSET = OptionRows.BAND_INSET;

    /** Height of an option row and of a card title. */
    static final int ROW = 22;

    static final int TITLE_H = 24;

    static final int FIELD_H = TextEditor.FIELD_H;
    static final int RAIL_ROW = 26;

    static final int ANIM_MS = 180;

    // ---- colors ----
    /**
     * The card lets the world show through: dark enough to read, light enough not to cover the
     * game.
     */
    // The design system colors (Theme). Over the world the card is slightly translucent: change an
    // option and see the effect behind it.
    static final int CARD_BG = 0xEC0A0614;

    static final int CARD_LINE = Theme.RULE_STRONG;
    static final int SURFACE = Widgets.SURFACE;
    static final int SURFACE_HOVER = Widgets.SURFACE_HOVER;
    static final int ACCENT = Theme.ACCENT;
    static final int TEXT = Theme.INK;

    /**
     * Mod chosen last time: someone who opens it in the middle of a fight returns to the same
     * place. {@code -Dsteinloader.diag.panelPage=<page title>} chooses the first one (tests).
     */
    static String lastPage = System.getProperty("steinloader.diag.panelPage", "");

    /**
     * Open sections and where the list was, per page: reopening lands exactly where it stopped, not
     * at the top.
     */
    static final Map<String, Set<String>> openByPage = new HashMap<>();

    static final Map<String, Integer> scrollByPage = new HashMap<>();

    /** Sections with "More options" open, per page and section. */
    static final Set<String> moreShown = new HashSet<>();

    final GuiScreen parent;
    final List<Page> pages;

    /** Name of the only page (opened by {@code Panel.openOnly}), or null with all of them. */
    final String only;

    int selected;
    int scroll;
    int contentH;

    /** Section to bring to the top on the next draw (openSection), or null. */
    String reveal;

    // ---- animation ----
    long openedAt;
    long lastFrame;

    /** How open each section is (0 to 1), by name. */
    final Map<String, Float> grow = new HashMap<>();

    /** Position of each option's switch (0 to 1), by the row it is on. */
    final Map<String, Float> knobs = new HashMap<>();

    /**
     * The rail marker: where it is now, in pixels, to slide to the chosen page. Measured with the
     * rail unscrolled, so scrolling the rail does not make it slide.
     */
    float railMark = -1.0F;

    /** How far the rail is scrolled, in pixels: with many mods its pages do not fit the card. */
    int railScroll;

    /** The text field being edited. */
    final TextEditor text = new TextEditor();

    /** The search in the header (only with every page, not on a single mod's Panel). */
    final PanelSearch search = new PanelSearch();

    /** {@link #pageKey} of the search results: no page title can be it. */
    static final String SEARCH_KEY = "\u0000search";

    /** Where each content row ended up in the drawn frame, for clicks. */
    final List<Row> rows = new ArrayList<>();

    /** Where each rail item ended up. */
    final List<int[]> railRows = new ArrayList<>();

    /** Scrollbar being dragged. */
    boolean dragging;

    /** Option.Slider track being dragged. */
    final SliderDrag slider = new SliderDrag();

    int dragGrab;

    // ---- frame geometry ----
    int cardX;
    int cardY;
    int cardW;
    int cardH;
    int listX;
    int listW;
    int listY;
    int listH;

    /** What a drawn row is. */
    enum Kind {
        SECTION,
        OPTION,
        TEXT,
        ITEMS,
        MORE_ROW,
        RESTORE,
        ROWS,
        SCREEN
    }

    /** A drawn row: what it is and where it ended up. */
    static final class Row {
        final Kind kind;
        final int index;
        final int y;
        final int h;
        final String section;

        Row(Kind kind, int index, int y, int h, String section) {
            this.kind = kind;
            this.index = index;
            this.y = y;
            this.h = h;
            this.section = section;
        }
    }

    /** The page shown: the search results while a query is typed, else the chosen one. */
    Page page() {
        if (search.active()) {
            return search.results();
        }
        return selected >= 0 && selected < pages.size() ? pages.get(selected) : null;
    }

    String pageKey() {
        if (search.active()) {
            return SEARCH_KEY;
        }
        Page p = page();
        return p == null ? "" : PanelState.title(p);
    }

    /** Is the search field shown (every page, more than one of them)? */
    boolean hasSearch() {
        return hasRail();
    }

    /**
     * The search's query changed: the content starts from the top, with no field or slider of the
     * previous content still taken.
     */
    void searchChanged() {
        scroll = 0;
        text.blur();
        slider.focus(null);
    }

    /**
     * From a group of the search results to where it lives: the query is emptied and the mod's page
     * opens with that section open and at the top.
     */
    void searchJump(String group) {
        PanelSearch.Origin o = search.origin(group);
        search.clear();
        search.focus(false);
        searchChanged();
        if (o == null || o.page() >= pages.size()) {
            return;
        }
        selected = o.page();
        lastPage = PanelState.title(pages.get(selected));
        if (o.section() != null) {
            Set<String> open = open();
            open.clear();
            open.add(o.section());
            reveal = o.section();
        }
    }

    /**
     * The page's open sections. On a page that was never opened, the first section comes already
     * open: a page with only closed titles does not show what is inside, and someone who has never
     * touched it does not know they open.
     */
    Set<String> open() {
        if (search.active()) {
            return search.sections(); // every group of the results open
        }
        String key = pageKey();
        Set<String> open = openByPage.get(key);
        if (open == null) {
            open = new LinkedHashSet<>();
            Page page = page();
            if (page != null) {
                for (PanelEntry e : PanelState.entries(page)) {
                    if (e.section != null) {
                        open.add(e.section);
                        break;
                    }
                }
            }
            openByPage.put(key, open);
        }
        return open;
    }

    boolean isOpen(String section) {
        return open().contains(section);
    }

    /**
     * One section open at a time: opening one closes the other. With all of them open, the page
     * turned back into the same wall of text this design came to undo.
     */
    void toggleSection(String section) {
        Set<String> open = open();
        boolean was = open.contains(section);
        open.clear();
        if (!was) {
            open.add(section);
        }
        text.blur();
    }

    static boolean hasAdvanced(List<PanelEntry> all, int from, int to) {
        return countAdvanced(all, from, to) > 0;
    }

    static int countAdvanced(List<PanelEntry> all, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) {
            PanelEntry e = all.get(i);
            n += e.option != null && PanelState.isAdvanced(e.option) ? 1 : 0;
        }
        return n;
    }

    static Kind kindOf(PanelEntry e) {
        if (e.rows != null) {
            return Kind.ROWS;
        }
        if (e.items != null) {
            return Kind.ITEMS;
        }
        if (e.option instanceof Option.Text) {
            return Kind.TEXT;
        }
        if (e.option != null && PanelState.isRestore(e.option)) {
            return Kind.RESTORE;
        }
        if (e.option != null && PanelState.isScreen(e.option)) {
            return Kind.SCREEN;
        }
        return Kind.OPTION;
    }

    int rowHeight(PanelEntry e) {
        if (e.rows != null) {
            int n = e.rows.get().size();
            return n == 0 ? PanelLists.ITEM_H : n * PanelLists.ITEM_H + 2;
        }
        if (e.items != null) {
            List<String> items = e.items.get();
            if (items.isEmpty()) {
                return 0;
            }
            return PanelLists.chipLines(items, listW - INSET * 2) * (PanelLists.CHIP_H + 2) + 4;
        }
        int field = TextEditor.FIELD_TOP + FIELD_H;
        if (e.option instanceof Option.Text) {
            int d = descriptionHeight(e.option, listW - INSET * 2);
            return field + (d > 0 ? d : FIELD_BOTTOM);
        }
        return ROW + descriptionHeight(e.option, listW - INSET * 2);
    }

    /**
     * The part of a row that answers the pointer: an option's own line, not its description (the
     * description is text to read, below the hover band). Lists and fields take all of it.
     */
    static int hitHeight(PanelEntry e, int h) {
        Kind k = kindOf(e);
        return k == Kind.OPTION || k == Kind.SCREEN || k == Kind.RESTORE ? Math.min(h, ROW) : h;
    }

    /** Line height of an option's description ({@code Option.describe}). */
    static final int DESC_LINE = 9;

    /** Space between the row's hover band and its description's first line. */
    static final int DESC_TOP = 1;

    /** Space under a description's last line, before the next row. */
    static final int DESC_BOTTOM = 4;

    /** Space under a text field with no description. */
    static final int FIELD_BOTTOM = 4;

    /**
     * The extra height of an option's description under its label, margins included: 0 without one.
     */
    static int descriptionHeight(Option o, int w) {
        String d = o == null ? null : PanelState.description(o);
        return d == null
                ? 0
                : DESC_TOP
                        + descriptionLines(d, w - descriptionIndent(o)).size() * DESC_LINE
                        + DESC_BOTTOM;
    }

    /**
     * A description broken into lines of up to {@code w}, by word, measured in the mono face it is
     * drawn with (the running text face is narrower: measured with it, lines ran past the card).
     */
    static List<String> descriptionLines(String d, int w) {
        List<String> out = new ArrayList<>();
        for (String par : d.split("\n")) {
            String line = "";
            for (String word : par.split(" ")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && Ui.monoWidth(next) > w) {
                    out.add(line);
                    line = word;
                } else {
                    line = next;
                }
            }
            out.add(line);
        }
        return out;
    }

    /**
     * How far an option's description moves right: as far as its label does when the mod indents it
     * with leading spaces (a sub-option), so the text stays under its own name.
     */
    static int descriptionIndent(Option o) {
        String label = o.label;
        int n = 0;
        while (label != null && n < label.length() && label.charAt(n) == ' ') {
            n++;
        }
        return n == 0 ? 0 : Ui.width(label.substring(0, n));
    }

    /**
     * Where a section's title switch sits: its left x (the switch is 20 wide), for draw and click.
     */
    int sectionSwitchX() {
        return listX + listW - 48;
    }

    /** Summary of a closed section: how many switches are on, or the value of the single option. */
    String summary(List<PanelEntry> all, int from, int to) {
        int on = 0;
        int total = 0;
        String single = null;
        for (int i = from; i < to; i++) {
            Option o = all.get(i).option;
            if (o == null || PanelState.isRestore(o)) {
                continue;
            }
            Boolean state = PanelState.state(o);
            if (state != null) {
                total++;
                on += state ? 1 : 0;
            } else if (single == null) {
                single = PanelState.value(o);
            }
        }
        if (total >= 2) {
            return I18n.format("steinloader.panel.count", on, total);
        }
        return single == null ? "" : Ui.trim(single, 90);
    }

    int barX() {
        return listX + listW + 2;
    }

    boolean overBar(int mx, int my) {
        return mx >= barX() - 3 && mx < barX() + 6 && my >= listY && my < listY + listH;
    }

    boolean inList(int my) {
        return my >= listY && my < listY + listH;
    }

    int maxScroll() {
        return Math.max(0, contentH - listH);
    }

    /** The rail is shown: every page, more than one of them. */
    boolean hasRail() {
        return only == null && pages.size() > 1;
    }

    /** Top of the rail's visible part, just under the header's line. */
    int railTop() {
        return cardY + HEAD_H - 3;
    }

    /** Height of the rail's visible part, down to just above the card's bottom edge. */
    int railH() {
        return cardH - HEAD_H;
    }

    /** All the rail's rows, with the space above the first and below the last. */
    int railContentH() {
        return 9 + pages.size() * RAIL_ROW + 4;
    }

    int railMaxScroll() {
        return Math.max(0, railContentH() - railH());
    }

    boolean inRail(int mx, int my) {
        return hasRail()
                && mx >= cardX
                && mx < cardX + RAIL_W
                && my >= railTop()
                && my < railTop() + railH();
    }

    PanelBase(List<Page> pages, GuiScreen parent, String only) {
        this.pages = pages;
        this.parent = parent;
        this.only = only;
        String want = only != null ? only : lastPage;
        for (int i = 0; i < pages.size(); i++) {
            if (PanelState.title(pages.get(i)).equals(want)) {
                selected = i;
            }
        }
        scroll = scrollByPage.getOrDefault(pageKey(), 0);
    }
}
