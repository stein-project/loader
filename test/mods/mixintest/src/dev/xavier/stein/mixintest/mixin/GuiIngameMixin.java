/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixintest.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.xavier.stein.mixintest.MixinTest;

import net.minecraft.client.gui.GuiIngame;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts the calls of {@code GuiIngame.showCrosshair}; optionally hides the crosshair. */
@Mixin(GuiIngame.class)
public abstract class GuiIngameMixin {

    @Inject(method = "showCrosshair", at = @At("HEAD"))
    private void mixintest$count(CallbackInfoReturnable<Boolean> cir) {
        MixinTest.injects++;
        if (MixinTest.injects == MixinTest.THROW_AFTER) {
            throw new IllegalStateException("mixintest: thrown on purpose");
        }
    }

    @ModifyReturnValue(method = "showCrosshair", at = @At("RETURN"))
    private boolean mixintest$hide(boolean shown) {
        MixinTest.returns++;
        return shown && !MixinTest.HIDE;
    }
}
