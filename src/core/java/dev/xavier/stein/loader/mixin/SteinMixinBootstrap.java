/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.spongepowered.asm.service.IMixinServiceBootstrap;

/** Tells Mixin which service runs it: {@link SteinMixinService}, the Stein launch's own. */
public final class SteinMixinBootstrap implements IMixinServiceBootstrap {

    @Override
    public String getName() {
        return "Stein";
    }

    @Override
    public String getServiceClassName() {
        return SteinMixinService.class.getName();
    }

    @Override
    public void bootstrap() {
        // nothing to prepare: the launch has already built the game's class loader
    }
}
