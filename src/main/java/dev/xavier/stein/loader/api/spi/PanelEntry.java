/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.spi;

import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A page row: a section title, an option, a list, or something that opens a screen.
 *
 * <p><b>Not for mods.</b> {@code Page} builds them and the Panel reads them.
 */
public final class PanelEntry {
    /** Section title, or null. */
    public final String section;

    /** The switch on a section's title: reads it, or null for a title without a switch. */
    public final BooleanSupplier sectionOn;

    /** The switch on a section's title: stores it, or null. */
    public final Consumer<Boolean> sectionSet;

    /** The option, or null. */
    public final Option option;

    /** Label of what opens a screen, or null. */
    public final String label;

    /**
     * Receives the screen it came from (to go back) and returns the screen to open (GuiScreen), or
     * null.
     */
    public final Function<Object, Object> screen;

    /** Clickable list, or null. */
    public final Supplier<List<String>> items;

    /** What to do with the clicked item, or null. */
    public final Consumer<String> onClick;

    /** Empty list text, or null. */
    public final String empty;

    /** The click removes the item from the list (red under the mouse) instead of choosing it. */
    public final boolean removes;

    /** List of {@link Page.Item} (one row per thing, with a trash can), or null. */
    public final Supplier<List<Page.Item>> rows;

    public PanelEntry(
            String section,
            Option option,
            String label,
            Function<Object, Object> screen,
            Supplier<List<String>> items,
            Consumer<String> onClick,
            String empty,
            boolean removes,
            Supplier<List<Page.Item>> rows) {
        this(section, null, null, option, label, screen, items, onClick, empty, removes, rows);
    }

    public PanelEntry(
            String section,
            BooleanSupplier sectionOn,
            Consumer<Boolean> sectionSet,
            Option option,
            String label,
            Function<Object, Object> screen,
            Supplier<List<String>> items,
            Consumer<String> onClick,
            String empty,
            boolean removes,
            Supplier<List<Page.Item>> rows) {
        this.section = section;
        this.sectionOn = sectionOn;
        this.sectionSet = sectionSet;
        this.option = option;
        this.label = label;
        this.screen = screen;
        this.items = items;
        this.onClick = onClick;
        this.empty = empty;
        this.removes = removes;
        this.rows = rows;
    }
}
