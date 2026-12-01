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
 * NameLabelStyle} object a mod hands out gets a slot the first time it is seen, and keeps it, so
 * the renderer's caches per style stay valid frame after frame.
 *
 * <p>Compared by identity, the cheapest lookup per label (mods keep their styles in fields). The
 * slots run out after {@code NameStyle.SLOTS - 1} different objects; past that the label uses the
 * global style, and the log says so once. Game thread only.
 */
final class LabelStyles {

    private static final NameLabelStyle[] STYLES = new NameLabelStyle[NameStyle.SLOTS];
    private static boolean warned;

    private LabelStyles() {}

    /** The slot of {@code style}; 0 (the global style) for null or when the slots ran out. */
    static int slot(NameLabelStyle style) {
        if (style == null) {
            return 0;
        }
        for (int i = 1; i < STYLES.length; i++) {
            NameLabelStyle s = STYLES[i];
            if (s == style) {
                return i;
            }
            if (s == null) {
                STYLES[i] = style;
                NameStyle.define(
                        i,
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
                return i;
            }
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
}
