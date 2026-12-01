/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.loader.mixin.Guard;

/**
 * Carries the failure guard's news (D12) to the Loader: a mod whose mixin handler threw is marked
 * failed and stops entirely (events, HUD, keys), not only its handlers.
 */
final class MixinState implements Guard.Listener {

    private final Loader loader;

    private MixinState(Loader loader) {
        this.loader = loader;
    }

    static void listen(Loader loader) {
        Guard.listener(new MixinState(loader));
    }

    @Override
    public void failed(String modId, Throwable error) {
        loader.mixinFailed(modId, error);
    }
}
