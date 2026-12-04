/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.bridge.hooks.VanillaHud;

import net.minecraft.client.Minecraft;

import org.lwjgl.input.Mouse;

/**
 * The game-side work of the chat API: the text under the mouse. The message store itself is the
 * Bridge's ({@code engine.ChatLines}, {@code engine.ChatView}, {@code engine.ChatInput}).
 */
final class ChatOps {

    private ChatOps() {}

    /** The text under the mouse in the open chat, the way GuiChat finds it for a click. */
    static Object hoveredText() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI == null) {
            return null;
        }
        try {
            return VanillaHud.chatComponent(mc.ingameGUI.getChatGUI(), Mouse.getX(), Mouse.getY());
        } catch (Throwable e) {
            Log.info("loader", "chat text under the mouse: " + e);
            return null;
        }
    }
}
