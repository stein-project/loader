/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.trace.Flight;
import dev.xavier.stein.bridge.trace.Report;

import net.minecraft.client.Minecraft;

import java.io.File;
import java.util.function.Consumer;

/**
 * The Log tab's diagnostics, on top of the Bridge's: the flight recording (on and off with the game
 * running, kept in the Loader's settings), saving its last minutes, and the problem report. A
 * Bridge from before them (0.1.38 or older) has none of these classes: then {@link #available} is
 * false and the tab shows nothing new — no call below runs, so none of them is ever loaded.
 */
public final class Diagnostics {

    private static final boolean BRIDGE_HAS_IT = present("dev.xavier.stein.bridge.trace.Flight");

    /** What the last action said, for the tab: a lang key and its argument. */
    private static volatile String messageKey;

    private static volatile String messageArg = "";
    private static volatile File savedBefore;
    private static volatile boolean waitingForSave;

    /**
     * The player's own choice in the Log tab, which is what gets stored: a recording started by the
     * Stein Client's diagnostic mode (-Dsteinbridge.jfr) belongs to that session only.
     */
    private static boolean wanted;

    private Diagnostics() {}

    /** The flight recording can be used: the Bridge has it and the Java can record. */
    public static boolean available() {
        return BRIDGE_HAS_IT && Flight.available();
    }

    /** The report can be built: the Bridge has it. */
    public static boolean canReport() {
        return BRIDGE_HAS_IT;
    }

    public static boolean recording() {
        return BRIDGE_HAS_IT && Flight.running();
    }

    /** The choice to store. */
    static boolean wanted() {
        return wanted;
    }

    /** Starts or stops the recording; the Loader stores the choice. */
    static void setRecording(boolean on) {
        if (!available()) {
            return;
        }
        wanted = on;
        if (on) {
            Flight.start();
        } else {
            Flight.stop();
        }
    }

    /** Saves the last minutes of the recording (on the Bridge's own thread). */
    public static void saveRecording() {
        if (!recording()) {
            say("steinloader.log.notRecording", "");
            return;
        }
        savedBefore = Flight.lastSaved();
        if (Flight.save("manual")) {
            waitingForSave = true;
            say("steinloader.log.saving", "");
        }
    }

    /** Builds the problem report and opens its folder when it is ready. */
    public static void report(Consumer<File> opened) {
        if (!BRIDGE_HAS_IT) {
            return;
        }
        File gameDir = Minecraft.getMinecraft().mcDataDir;
        boolean started =
                Report.build(
                        gameDir,
                        f -> {
                            if (f == null) {
                                say("steinloader.log.reportFailed", "");
                                return;
                            }
                            say("steinloader.log.reportDone", f.getName());
                            opened.accept(f.getParentFile());
                        });
        if (started) {
            say("steinloader.log.building", "");
        }
    }

    /** The message for the tab (lang key), or null; also notices a finished save. */
    public static String messageKey() {
        if (waitingForSave && BRIDGE_HAS_IT) {
            File now = Flight.lastSaved();
            if (now != null && now != savedBefore) {
                waitingForSave = false;
                say("steinloader.log.saved", now.getName());
            }
        }
        return messageKey;
    }

    public static String messageArg() {
        return messageArg;
    }

    private static void say(String key, String arg) {
        messageArg = arg;
        messageKey = key;
    }

    private static boolean present(String name) {
        try {
            Class.forName(name, false, Diagnostics.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
