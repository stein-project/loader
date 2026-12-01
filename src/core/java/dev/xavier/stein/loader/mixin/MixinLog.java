/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.spongepowered.asm.logging.Level;
import org.spongepowered.asm.logging.LoggerAdapterAbstract;

/**
 * Mixin's log lines in the game's output, tagged {@code [mixin]}, like the Bridge's own lines.
 * Debug and trace lines only with {@code -Dsteinloader.debugMixin=true}.
 */
final class MixinLog extends LoggerAdapterAbstract {

    static final boolean DEBUG = Boolean.getBoolean("steinloader.debugMixin");

    MixinLog(String id) {
        super(id);
    }

    @Override
    public String getType() {
        return "Stein";
    }

    private static boolean shown(Level level) {
        return DEBUG || (level != Level.DEBUG && level != Level.TRACE);
    }

    @Override
    public void catching(Level level, Throwable t) {
        if (shown(level)) {
            System.out.println("[mixin] " + level + " caught " + t);
            t.printStackTrace(System.out);
        }
    }

    @Override
    public void log(Level level, String message, Object... params) {
        if (!shown(level)) {
            return;
        }
        FormattedMessage m = new FormattedMessage(message, params);
        System.out.println("[mixin] " + level + " " + m.getMessage());
        if (m.hasThrowable()) {
            m.getThrowable().printStackTrace(System.out);
        }
    }

    @Override
    public void log(Level level, String message, Throwable t) {
        if (shown(level)) {
            System.out.println("[mixin] " + level + " " + message);
            if (t != null) {
                t.printStackTrace(System.out);
            }
        }
    }

    @Override
    public <T extends Throwable> T throwing(T t) {
        log(Level.DEBUG, "throwing", t);
        return t;
    }
}
