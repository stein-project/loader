/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

import dev.xavier.stein.loader.api.spi.PanelEntry;
import dev.xavier.stein.loader.api.spi.PanelState;

import java.util.List;

/** The screens' access to the runtime state of options and pages ({@link PanelState}). */
final class OptionAccess implements PanelState.Access {

    @Override
    public String value(Option o) {
        return o.value();
    }

    @Override
    public void click(Option o, boolean forward) {
        o.click(forward);
    }

    @Override
    public Boolean state(Option o) {
        return o.state();
    }

    @Override
    public String text(Option o) {
        return o.text();
    }

    @Override
    public boolean isVisible(Option o) {
        return o.isVisible();
    }

    @Override
    public boolean isStepped(Option o) {
        return o.isStepped();
    }

    @Override
    public boolean isAdvanced(Option o) {
        return o.isAdvanced();
    }

    @Override
    public boolean isKeyRow(Option o) {
        return o.isKeyRow();
    }

    @Override
    public boolean isRestore(Option o) {
        return o.isRestore();
    }

    @Override
    public boolean isScreen(Option o) {
        return o.isScreen();
    }

    @Override
    public String description(Option o) {
        return o.description();
    }

    @Override
    public Option.Key key(Option o) {
        return o.key();
    }

    @Override
    public Option.Check check(Option o) {
        return o.check();
    }

    @Override
    public String hint(Option.Check c) {
        return c.hint();
    }

    @Override
    public boolean isOn(Option.Check c) {
        return c.isOn();
    }

    @Override
    public void toggle(Option.Check c) {
        c.toggle();
    }

    @Override
    public boolean isListening(Option.Key k) {
        return k.isListening();
    }

    @Override
    public boolean keyPressed(Option.Key k, int keyCode) {
        return k.keyPressed(keyCode);
    }

    @Override
    public boolean mousePressed(Option.Key k, int button) {
        return k.mousePressed(button);
    }

    @Override
    public int code(Option.Key k) {
        return k.code();
    }

    @Override
    public double get(Option.Slider s) {
        return s.get();
    }

    @Override
    public void set(Option.Slider s, double v) {
        s.set(v);
    }

    @Override
    public float fraction(Option.Slider s) {
        return s.fraction();
    }

    @Override
    public void setFraction(Option.Slider s, float f) {
        s.setFraction(f);
    }

    @Override
    public String title(Page p) {
        return p.title();
    }

    @Override
    public String icon(Page p) {
        return p.icon();
    }

    @Override
    public List<PanelEntry> entries(Page p) {
        return p.entries();
    }
}
