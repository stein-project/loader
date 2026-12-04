/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinedge.mixin;

import dev.xavier.stein.mixinedge.MixinEdge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** The HUD's frame and tick: argument changes, a constructor and a field, all as they were. */
@Mixin(GuiIngame.class)
public abstract class GuiIngameEdgeMixin {

    @ModifyArgs(
            method = "renderGameOverlay",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V"))
    private void mixinedge$color(Args args) {
        MixinEdge.modifyArgs++;
        args.set(3, (Float) args.get(3));
    }

    @ModifyArg(
            method = "renderGameOverlay",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/GlStateManager;tryBlendFuncSeparate(IIII)V"),
            index = 2)
    private int mixinedge$blend(int src, int dst, int srcAlpha, int dstAlpha) {
        if (++MixinEdge.modifyArg == MixinEdge.THROW_AT) {
            throw new IllegalStateException("mixinedge: thrown on purpose");
        }
        return srcAlpha;
    }

    @Redirect(
            method = "renderGameOverlay",
            at = @At(value = "NEW", target = "net/minecraft/client/gui/ScaledResolution"))
    private ScaledResolution mixinedge$resolution(Minecraft mc) {
        MixinEdge.created++;
        return new ScaledResolution(mc);
    }

    @Redirect(
            method = "updateTick",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/client/gui/GuiIngame;updateCounter:I",
                            opcode = Opcodes.GETFIELD))
    private int mixinedge$readCounter(GuiIngame self) {
        MixinEdge.reads++;
        return self.updateCounter;
    }

    @Redirect(
            method = "updateTick",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/client/gui/GuiIngame;updateCounter:I",
                            opcode = Opcodes.PUTFIELD))
    private void mixinedge$writeCounter(GuiIngame self, int value) {
        MixinEdge.writes++;
        self.updateCounter = value;
    }
}
