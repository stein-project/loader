/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.bridge.engine.NameStyle;
import dev.xavier.stein.loader.api.draw.NameLabelStyle;

/**
 * The per-entity label styles in the Bridge's style slots ({@link NameStyle#define}): each {@link
 * NameLabelStyle} object a mod hands out gets a slot the first time it is seen, and keeps it while
 * labels use it, so the renderer's caches per style stay valid frame after frame.
 *
 * <p>Compared by identity, the cheapest lookup per label (mods keep their styles in fields). When
 * the {@code NameStyle.SLOTS - 1} slots are taken, the slot no label used for the longest time (at
 * least {@link #IDLE_NANOS}) takes the new style: a mod whose options build a new style on every
 * change (a slider being dragged) does not run out of slots. Only with more styles than slots on
 * screen at once does a label use the global style, and the log says so once. Game thread only.
 */
final class LabelStyles {

    /** How long a slot must go unused before another style may take it. */
    private static final long IDLE_NANOS = 1_000_000_000L;

    private static final NameLabelStyle[] STYLES = new NameLabelStyle[NameStyle.SLOTS];

    /** When each slot was last used (System.nanoTime). */
    private static final long[] USED = new long[NameStyle.SLOTS];

    private static boolean warned;

    private LabelStyles() {}

    /** The slot of {@code style}; 0 (the global style) for null or when the slots ran out. */
    static int slot(NameLabelStyle style) {
        if (style == null) {
            return 0;
        }
        long now = System.nanoTime();
        int idle = 0;
        for (int i = 1; i < STYLES.length; i++) {
            NameLabelStyle s = STYLES[i];
            if (s == style) {
                USED[i] = now;
                return i;
            }
            if (s == null) {
                return define(i, style, now);
            }
            if (now - USED[i] > IDLE_NANOS && (idle == 0 || USED[i] < USED[idle])) {
                idle = i;
            }
        }
        if (idle > 0) {
            return define(idle, style, now);
        }
        if (!warned) {
            warned = true;
            Log.info(
                    "loader",
                    "NameLabelDecor: more than "
                            + (STYLES.length - 1)
                            + " different label styles; the rest use the global style (keep"
                            + " styles in fields instead of building them per call)");
        }
        return 0;
    }

    private static int define(int slot, NameLabelStyle style, long now) {
        STYLES[slot] = style;
        USED[slot] = now;
        NameStyle.define(
                slot,
                style.background,
                style.backgroundColor,
                style.paddingX,
                style.paddingY,
                style.cornerRadius,
                style.textShadow,
                style.textColor,
                style.plainText,
                style.scale,
                style.heightOffset);
        return slot;
    }
}
