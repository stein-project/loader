/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import dev.xavier.stein.bridge.core.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which mods the player disabled ({@code "disabled"} of config/steinloader.json, plus {@code
 * -Dsteinloader.disable=id1,id2} for one run): what the launch needs before the game exists. The
 * rest of that file belongs to the Loader API (LoaderConfig).
 */
final class DisabledMods {

    private DisabledMods() {}

    static Set<String> read(File configFile) {
        Set<String> disabled = new TreeSet<>();
        String extra = System.getProperty("steinloader.disable");
        if (extra != null) {
            for (String id : extra.split(",")) {
                if (!id.isBlank()) {
                    disabled.add(id.trim());
                }
            }
        }
        if (!configFile.isFile()) {
            return disabled;
        }
        try (Reader r =
                new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8)) {
            JsonElement root = new JsonParser().parse(r);
            JsonElement list = root.isJsonObject() ? root.getAsJsonObject().get("disabled") : null;
            if (list != null && list.isJsonArray()) {
                for (JsonElement e : list.getAsJsonArray()) {
                    disabled.add(e.getAsString());
                }
            }
        } catch (IOException | RuntimeException e) {
            Log.info("loader", configFile + " unreadable, continuing with all mods enabled: " + e);
        }
        return disabled;
    }
}
