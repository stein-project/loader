/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import java.util.Locale;

/** Number formatting for the screen, the HUD line and the export. */
final class Numbers {

    private Numbers() {}

    /** Milliseconds with the digits that matter: "0.004", "1.25", "16.7", "120". */
    static String ms(double v) {
        if (v < 1) {
            return String.format(Locale.ROOT, "%.3f", v);
        }
        if (v < 10) {
            return String.format(Locale.ROOT, "%.2f", v);
        }
        return String.format(Locale.ROOT, v < 100 ? "%.1f" : "%.0f", v);
    }

    /** A share of the frame: "0.4%", "12%". */
    static String percent(double fraction) {
        double p = fraction * 100;
        return String.format(Locale.ROOT, p < 10 ? "%.1f%%" : "%.0f%%", p);
    }

    /** A count per frame: "0", "3.5", "120". */
    static String count(double v) {
        if (v == 0) {
            return "0";
        }
        return String.format(Locale.ROOT, v < 10 ? "%.1f" : "%.0f", v);
    }

    /** Milliseconds as seconds: "0.25", "1". */
    static String seconds(int millis) {
        return millis % 1000 == 0
                ? Integer.toString(millis / 1000)
                : String.format(Locale.ROOT, "%.2f", millis / 1000.0).replaceAll("0+$", "");
    }

    /** Frames per second from a frame time. */
    static String fps(double frameMs) {
        return frameMs <= 0 ? "-" : String.format(Locale.ROOT, "%.0f", 1000 / frameMs);
    }
}
