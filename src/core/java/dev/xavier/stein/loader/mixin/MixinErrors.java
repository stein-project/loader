/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinErrorHandler;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * What a mixin that cannot be prepared or applied does: only its mod stops (D12). The mod is marked
 * failed, its handlers turned off, and Mixin is told to carry on with a warning instead of bringing
 * the game down. A mixin from outside the mods (none today) keeps Mixin's own decision.
 */
public final class MixinErrors implements IMixinErrorHandler {

    @Override
    public ErrorAction onPrepareError(
            IMixinConfig config, Throwable th, IMixinInfo mixin, ErrorAction action) {
        return handle(config, th, mixin, null, action);
    }

    @Override
    public ErrorAction onApplyError(
            String targetClassName, Throwable th, IMixinInfo mixin, ErrorAction action) {
        return handle(mixin == null ? null : mixin.getConfig(), th, mixin, targetClassName, action);
    }

    private static ErrorAction handle(
            IMixinConfig config,
            Throwable th,
            IMixinInfo mixin,
            String target,
            ErrorAction action) {
        MixinSetup setup = MixinSetup.current();
        if (setup == null
                || config == null
                || !setup.failConfig(config.getName(), mixin, target, th)) {
            return action;
        }
        return ErrorAction.WARN;
    }
}
