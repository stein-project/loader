/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.launch;

import java.io.File;
import java.util.List;

/**
 * What the Loader tells the launch before the game starts: which mods are enabled. Implemented by
 * the Loader inside the game's class loader ({@code dev.xavier.stein.loader.Boot}) and called by
 * {@link Launch} through this shared interface.
 *
 * <p>The implementation must not touch any game class: none may load before the mixins are ready.
 */
public interface ModSource {

    /**
     * Reads the mods folder and the Loader's configuration and returns the enabled mods, in start
     * order, each with its patched jar ready.
     *
     * @param gameDir the game directory ({@code --gameDir})
     */
    List<BootMod> discover(File gameDir);
}
