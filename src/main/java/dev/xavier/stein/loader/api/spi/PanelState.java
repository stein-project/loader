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

/**
 * The runtime state of options and pages, for the screens that draw and drive them (the Panel, the
 * HUD editor): the value shown, the click, the key picker waiting for a key, a slider's position.
 *
 * <p><b>Not for mods.</b> A mod only declares its options ({@link Option}, {@link Page}); what the
 * screens read stays out of the API, so it can change with them.
 */
public final class PanelState {

    /** What {@link Option} and {@link Page} give the screens (installed by Option). */
    public interface Access {
        /** See {@link PanelState#value}. */
        String value(Option o);

        /** See {@link PanelState#click}. */
        void click(Option o, boolean forward);

        /** See {@link PanelState#state}. */
        Boolean state(Option o);

        /** See {@link PanelState#text}. */
        String text(Option o);

        /** See {@link PanelState#isVisible}. */
        boolean isVisible(Option o);

        /** See {@link PanelState#isStepped}. */
        boolean isStepped(Option o);

        /** See {@link PanelState#isAdvanced}. */
        boolean isAdvanced(Option o);

        /** See {@link PanelState#isKeyRow}. */
        boolean isKeyRow(Option o);

        /** See {@link PanelState#isRestore}. */
        boolean isRestore(Option o);

        /** See {@link PanelState#isScreen}. */
        boolean isScreen(Option o);

        /** See {@link PanelState#description}. */
        String description(Option o);

        /** See {@link PanelState#key}. */
        Option.Key key(Option o);

        /** See {@link PanelState#check}. */
        Option.Check check(Option o);

        /** See {@link PanelState#hint}. */
        String hint(Option.Check c);

        /** See {@link PanelState#isOn}. */
        boolean isOn(Option.Check c);

        /** See {@link PanelState#toggle}. */
        void toggle(Option.Check c);

        /** See {@link PanelState#isListening}. */
        boolean isListening(Option.Key k);

        /** See {@link PanelState#keyPressed}. */
        boolean keyPressed(Option.Key k, int keyCode);

        /** See {@link PanelState#mousePressed}. */
        boolean mousePressed(Option.Key k, int button);

        /** See {@link PanelState#code}. */
        int code(Option.Key k);

        /** See {@link PanelState#get}. */
        double get(Option.Slider s);

        /** See {@link PanelState#set}. */
        void set(Option.Slider s, double v);

        /** See {@link PanelState#fraction}. */
        float fraction(Option.Slider s);

        /** See {@link PanelState#setFraction}. */
        void setFraction(Option.Slider s, float f);

        /** See {@link PanelState#title}. */
        String title(Page p);

        /** See {@link PanelState#icon}. */
        String icon(Page p);

        /** See {@link PanelState#entries}. */
        List<PanelEntry> entries(Page p);
    }

    private static volatile Access access;

    private PanelState() {}

    /**
     * Installs the access (Option does, once, when it loads).
     *
     * @param a the access
     * @throws IllegalStateException if one is installed already
     */
    public static void install(Access a) {
        if (access != null) {
            throw new IllegalStateException("panel state already installed");
        }
        access = a;
    }

    private static Access a() {
        Access x = access;
        if (x == null) {
            try {
                Class.forName(Option.class.getName(), true, PanelState.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
            x = access;
        }
        return x;
    }

    /** The value as shown on the option's button (may carry formatting codes). */
    public static String value(Option o) {
        return a().value(o);
    }

    /** Left button: next value; right: previous. */
    public static void click(Option o, boolean forward) {
        a().click(o, forward);
    }

    /** On or off, for the options with two states; null for the others. */
    public static Boolean state(Option o) {
        return a().state(o);
    }

    /** The label and the value, as one line ("Label: value"). */
    public static String text(Option o) {
        return a().text(o);
    }

    /** Does the option appear now (its visibleWhen)? */
    public static boolean isVisible(Option o) {
        return a().isVisible(o);
    }

    /** Does the option step through values (the Panel shows the arrows)? */
    public static boolean isStepped(Option o) {
        return a().isStepped(o);
    }

    /** Was the option marked advanced? */
    public static boolean isAdvanced(Option o) {
        return a().isAdvanced(o);
    }

    /** Is it a key row ({@code Option.keyRow}), whose whole row is the key label? */
    public static boolean isKeyRow(Option o) {
        return a().isKeyRow(o);
    }

    /** Is it a section's "Restore defaults"? */
    public static boolean isRestore(Option o) {
        return a().isRestore(o);
    }

    /** Is it a button that opens a screen ({@code Option.screen}, {@code Page.screen})? */
    public static boolean isScreen(Option o) {
        return a().isScreen(o);
    }

    /** The short description under the label ({@code Option.describe}), or null. */
    public static String description(Option o) {
        return a().description(o);
    }

    /** The row's key picker (withKey), or null. */
    public static Option.Key key(Option o) {
        return a().key(o);
    }

    /** The row's checkbox (withCheck), or null. */
    public static Option.Check check(Option o) {
        return a().check(o);
    }

    /** The checkbox's hint. */
    public static String hint(Option.Check c) {
        return a().hint(c);
    }

    /** Whether the checkbox is checked now. */
    public static boolean isOn(Option.Check c) {
        return a().isOn(c);
    }

    /** Flips the checkbox. */
    public static void toggle(Option.Check c) {
        a().toggle(c);
    }

    /** Is the key picker waiting for a key? */
    public static boolean isListening(Option.Key k) {
        return a().isListening(k);
    }

    /** A key that arrived while waiting; true if it was used. */
    public static boolean keyPressed(Option.Key k, int keyCode) {
        return a().keyPressed(k, keyCode);
    }

    /** A mouse button while waiting; true if it was used. */
    public static boolean mousePressed(Option.Key k, int button) {
        return a().mousePressed(k, button);
    }

    /** The key code (0 none; negative, mouse button: -100 + button). */
    public static int code(Option.Key k) {
        return a().code(k);
    }

    /** The slider's value. */
    public static double get(Option.Slider s) {
        return a().get(s);
    }

    /** Stores the slider's value, clamped to the range and the step. */
    public static void set(Option.Slider s, double v) {
        a().set(s, v);
    }

    /** Where the value is on the track, from 0 to 1. */
    public static float fraction(Option.Slider s) {
        return a().fraction(s);
    }

    /** Stores by position on the track (0 to 1): the drag. */
    public static void setFraction(Option.Slider s, float f) {
        a().setFraction(s, f);
    }

    /** The page's name. */
    public static String title(Page p) {
        return a().title(p);
    }

    /** The page's icon name, or empty. */
    public static String icon(Page p) {
        return a().icon(p);
    }

    /** The page's rows, in order. */
    public static List<PanelEntry> entries(Page p) {
        return a().entries(p);
    }

    /** Whether nothing was added: an empty page does not appear in the Panel. */
    public static boolean isEmpty(Page p) {
        return a().entries(p).isEmpty();
    }
}
