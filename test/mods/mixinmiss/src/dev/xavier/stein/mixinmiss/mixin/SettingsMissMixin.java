/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinmiss.mixin;

import net.minecraft.client.settings.GameSettings;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Injects into a method GameSettings does not have: the injection finds nothing. */
@Mixin(GameSettings.class)
public abstract class SettingsMissMixin {

    @Inject(method = "noSuchMethod", at = @At("HEAD"), require = 1)
    private void mixinmiss$never(CallbackInfo ci) {}
}
