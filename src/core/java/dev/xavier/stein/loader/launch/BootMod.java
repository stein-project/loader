/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.launch;

import java.net.URL;
import java.util.List;

/**
 * An enabled mod as the launch sees it, before the game exists: where its classes are, its mixin
 * configurations and its priority. The Loader decides which mods these are ({@link ModSource}); the
 * launch puts them in the game's class loader and hands their mixins to Mixin.
 *
 * <p>Shared between the launch (application class loader) and the Loader (game class loader), so it
 * only holds JDK types.
 */
public final class BootMod {

    /** Default {@code "priority"} of steinmod.json, the same as Mixin's default. */
    public static final int DEFAULT_PRIORITY = 1000;

    /** The mod's id. */
    public final String id;

    /** The jar its classes come from (the patched copy in steinloader/cache). */
    public final URL jar;

    /** The mixin configuration files at the jar's root ({@code "mixins"} of steinmod.json). */
    public final List<String> mixins;

    /** The ids of the mods this one needs ({@code "depends"}): it cannot run without them. */
    public final List<String> depends;

    /** {@code "priority"} of steinmod.json: higher applies later (Mixin), runs later (events). */
    public final int priority;

    /** Position in {@link dev.xavier.stein.loader.mixin.Guard}'s tables; set by the launch. */
    public int index = -1;

    /**
     * Why the launch refused the mod's mixins: a translation key and its arguments, or null. A
     * refused mod does not join the game's class loader; the Loader shows the reason in the list.
     */
    public volatile String failureKey;

    public volatile Object[] failureArgs = new Object[0];

    public BootMod(String id, URL jar, List<String> mixins, int priority, List<String> depends) {
        this.id = id;
        this.jar = jar;
        this.mixins = List.copyOf(mixins);
        this.priority = priority;
        this.depends = List.copyOf(depends);
    }

    /** Marks the mod as refused, with a translatable reason. */
    public void fail(String key, Object... args) {
        failureArgs = args.clone();
        failureKey = key;
    }

    public boolean failed() {
        return failureKey != null;
    }

    @Override
    public String toString() {
        return id;
    }
}
