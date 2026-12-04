/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.perf;

import com.google.gson.JsonObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The Performance page's settings, without the game: the old Profiler mod's file is taken over
 * once, when the Loader's file has no "profiler" object yet (values repaired), and not again once
 * the Loader saved its own. Exits 0 when all is well, 1 on failure. Runs on every loader build.
 */
public final class PerfConfigTest {

    private static int failures;

    private PerfConfigTest() {}

    public static void main(String[] args) throws IOException {
        File dir = Files.createTempDirectory("perfconfig").toFile();
        File old = new File(dir, "steinprofiler.json");
        try {
            check("nothing to take over", "false", "" + PerfConfig.read(null, dir));
            Files.writeString(
                    old.toPath(),
                    "{\"refresh\": 3, \"sort\": 99, \"hudCount\": 9, \"hudP99\": true}",
                    StandardCharsets.UTF_8);
            check("old file taken over", "true", "" + PerfConfig.read(null, dir));
            PerfConfig c = PerfConfig.INSTANCE;
            check("values", "3 5 true", c.refresh + " " + c.hudCount + " " + c.hudP99);
            check("bad sort repaired", "" + ModTable.AVG, "" + c.sort);
            JsonObject saved = PerfConfig.write();
            check("Loader's own file wins", "false", "" + PerfConfig.read(saved, dir));
            check("same values", "3 5 true", c.refresh + " " + c.hudCount + " " + c.hudP99);
        } finally {
            old.delete();
            dir.delete();
        }
        if (failures > 0) {
            System.exit(1);
        }
        System.out.println("PerfConfigTest: ok");
    }

    private static void check(String name, String expected, String got) {
        if (!expected.equals(got)) {
            failures++;
            System.out.println("FAILED " + name + ": expected " + expected + ", got " + got);
        }
    }
}
