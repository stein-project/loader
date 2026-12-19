/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.gui;

import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.spi.PanelState;
import dev.xavier.stein.ui.Widgets;

/**
 * The drag of an {@link Option.Slider} track on a screen of option rows (the Panel, the grid
 * editor): pressing on the track starts it, the mouse moves the value, releasing ends it. While it
 * lasts, the slider is highlighted through {@link Widgets#sliding}.
 *
 * <p>It also keeps the slider the player clicked last: only that one takes the mouse wheel. Any
 * slider under the cursor used to take it, so scrolling down a page stopped at the first slider
 * that passed under the mouse and started changing its value.
 */
public final class SliderDrag {

    /** The slider being dragged, or null. */
    private Option.Slider sliding;

    /** The slider clicked last, which the wheel moves; null when none is. */
    private Option.Slider focused;

    /** Where the dragged track starts on screen. */
    private int trackX;

    /** A new screen starts with no slider taking the wheel, whatever the last one left. */
    public SliderDrag() {
        OptionRows.focused = null;
    }

    /**
     * A press on an option row (left edge {@code rowX}, width {@code rowW}): if it is the left
     * button on a slider's track, the value goes where the mouse is, the drag starts and true is
     * returned.
     */
    public boolean press(Option o, int button, int mx, int rowX, int rowW) {
        int track = rowX + rowW - Widgets.TRACK_W;
        if (o instanceof Option.Slider s && button == 0 && mx >= track - 4) {
            sliding = s;
            OptionRows.sliding = s;
            focus(s);
            trackX = track;
            PanelState.setFraction(s, (mx - track) / (float) Widgets.TRACK_W);
            return true;
        }
        return false;
    }

    /**
     * A click on an option row: a slider becomes the one the wheel moves, anything else (another
     * option, a section, the rail, null) lets go of it.
     */
    public void focus(Option o) {
        focused = o instanceof Option.Slider s ? s : null;
        OptionRows.focused = focused;
    }

    /** Is {@code o} the slider the wheel moves (clicked last)? */
    public boolean isFocused(Option o) {
        return o != null && o == focused;
    }

    /** The mouse moved: if a drag is on, the value follows it and true is returned. */
    public boolean drag(int mx) {
        if (sliding == null) {
            return false;
        }
        PanelState.setFraction(sliding, (mx - trackX) / (float) Widgets.TRACK_W);
        return true;
    }

    /** The button was released: ends the drag; true if there was one. */
    public boolean release() {
        boolean was = sliding != null;
        sliding = null;
        OptionRows.sliding = null;
        return was;
    }
}
