/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinedge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.xavier.stein.mixinedge.MixinEdge;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketThreadUtil;
import net.minecraft.util.IThreadListener;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Around the call that moves a packet to the game thread, which throws on purpose on the network
 * thread: that throwable is the original's, so the guard must let it through untouched (the mod not
 * blamed, the packet not handled twice).
 */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerEdgeMixin {

    @WrapOperation(
            method = "handleTimeUpdate",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V"))
    private void mixinedge$time(
            Packet packet, INetHandler handler, IThreadListener thread, Operation<Void> original) {
        MixinEdge.wrapped++;
        try {
            original.call(packet, handler, thread);
        } catch (RuntimeException e) {
            MixinEdge.wrappedThrew++;
            throw e;
        }
    }

    @Redirect(
            method = "handleEntityHeadLook",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V"))
    private void mixinedge$headLook(Packet packet, INetHandler handler, IThreadListener thread) {
        MixinEdge.redirected++;
        try {
            PacketThreadUtil.checkThreadAndEnqueue(packet, handler, thread);
        } catch (RuntimeException e) {
            MixinEdge.redirectedThrew++;
            throw e;
        }
    }
}
