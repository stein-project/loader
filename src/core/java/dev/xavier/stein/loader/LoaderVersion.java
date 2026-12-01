/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * The Stein Loader's version, for the Loader core: the build writes it next to these classes
 * ({@code steinloader/version.txt}) from the {@code VERSION} of the Loader API, which is released
 * together with the core and is where the release scripts read it.
 */
public final class LoaderVersion {

    /**
     * Minimum Bridge version. The Loader uses what the Bridge provides (the events, the graphics,
     * the log): with an older Bridge it loads no mod at all and writes the reason in the list.
     */
    public static final String MIN_BRIDGE = "0.1.20";

    private static final String VERSION = read();

    private LoaderVersion() {}

    /** This Loader's version ("0.1.35"); "0" if the build did not write it. */
    public static String get() {
        return VERSION;
    }

    private static String read() {
        try (InputStream in = LoaderVersion.class.getResourceAsStream("/steinloader/version.txt")) {
            return in == null ? "0" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "0";
        }
    }
}
