/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.xavier.stein.bridge.core.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * The Performance page's settings, kept in the Loader's own file (config/steinloader.json, object
 * {@code "profiler"}). The first time that object is missing, the settings of the old Profiler mod
 * (config/steinprofiler.json, same field names) are taken over once.
 */
public final class PerfConfig {

    /** The refresh rates offered, in milliseconds (the measurement window). */
    static final int[] REFRESH_MS = {250, 500, 1000, 2000, 5000};

    /** The one instance, read with the Loader's configuration. */
    static final PerfConfig INSTANCE = new PerfConfig();

    /** Index in {@link #REFRESH_MS}: one second, steady enough to read and quick to react. */
    int refresh = 2;

    /** The table's sort column (one of ModTable's columns): the average, costliest first. */
    int sort = ModTable.AVG;

    /** How many mods the HUD line shows (1 to 5). */
    int hudCount = 3;

    /** The HUD line also shows each mod's 99th percentile. */
    boolean hudP99 = false;

    PerfConfig() {}

    /** Repairs what a hand-edited file may leave. */
    void normalize() {
        if (refresh < 0 || refresh >= REFRESH_MS.length) {
            refresh = 2;
        }
        if (sort < 0 || sort >= ModTable.COLUMNS) {
            sort = ModTable.AVG;
        }
        hudCount = Math.max(1, Math.min(5, hudCount));
    }

    int refreshMs() {
        return REFRESH_MS[refresh];
    }

    /**
     * Reads the settings from the Loader's file ({@code saved}, null when it has none yet: then
     * from the old Profiler mod's file, once).
     *
     * @param saved the {@code "profiler"} object of config/steinloader.json, or null
     * @param configDir the game's config folder
     * @return true when the settings were taken from the old mod's file (the Loader saves them)
     */
    public static boolean read(JsonObject saved, File configDir) {
        PerfConfig c = INSTANCE;
        boolean migrated = false;
        JsonObject o = saved;
        if (o == null) {
            o = oldModFile(new File(configDir, "steinprofiler.json"));
            migrated = o != null;
        }
        if (o != null) {
            c.refresh = integer(o, "refresh", c.refresh);
            c.sort = integer(o, "sort", c.sort);
            c.hudCount = integer(o, "hudCount", c.hudCount);
            JsonElement p = o.get("hudP99");
            if (p != null && p.isJsonPrimitive()) {
                c.hudP99 = p.getAsBoolean();
            }
        }
        c.normalize();
        if (migrated) {
            Log.info("loader", "Performance: took over the old Profiler mod's settings");
        }
        return migrated;
    }

    /** The settings as the {@code "profiler"} object of config/steinloader.json. */
    public static JsonObject write() {
        PerfConfig c = INSTANCE;
        JsonObject o = new JsonObject();
        o.addProperty("refresh", c.refresh);
        o.addProperty("sort", c.sort);
        o.addProperty("hudCount", c.hudCount);
        o.addProperty("hudP99", c.hudP99);
        return o;
    }

    private static int integer(JsonObject o, String name, int fallback) {
        JsonElement e = o.get(name);
        try {
            return e != null && e.isJsonPrimitive() ? e.getAsInt() : fallback;
        } catch (RuntimeException bad) {
            return fallback;
        }
    }

    private static JsonObject oldModFile(File f) {
        if (!f.isFile()) {
            return null;
        }
        try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            JsonElement root = new JsonParser().parse(r);
            return root.isJsonObject() ? root.getAsJsonObject() : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
