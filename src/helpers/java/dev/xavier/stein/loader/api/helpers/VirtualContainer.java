/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Inventory;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.ScreenOpen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;

/**
 * Containers the server keeps open without the player seeing them: a chest opened by the server
 * that never shows its screen, or the screen of an open container taken away while the container
 * stays open. Clicks on it keep working ({@link Inventory#click}, through the window's slots), and
 * {@link Inventory#closeContainer} closes it.
 *
 * <p>The listener is shared and never stops as a whole; a request made by a mod that is turned off
 * before the container opens is dropped.
 *
 * <p>Built only on the public API: {@link ScreenOpen} (cancelled for the armed chest, before every
 * other listener) and the game's own classes. Game thread only.
 */
@Experimental(since = "0.2.0")
public final class VirtualContainer {

    /** Until when (nanos) the next container screen becomes virtual; 0 = disarmed. */
    private static long until;

    /** The mod that armed it (null: none): disarmed if that mod is turned off meanwhile. */
    private static String armedBy;

    private static boolean listening;

    private VirtualContainer() {}

    /**
     * The next container the server opens (within the next {@code millis}) becomes a <b>virtual
     * container</b>: really open (clicks on it work, and {@link Inventory#isContainerOpen} says
     * so), but with no screen at all — the player sees nothing, not even one frame, and the mouse
     * stays captured by the game. Close it with {@link Inventory#closeContainer}. 0 disarms.
     *
     * @param millis how long the request waits for the server
     */
    public static void openNext(long millis) {
        until = millis <= 0 ? 0L : System.nanoTime() + millis * 1_000_000L;
        armedBy = Callers.caller();
        if (until != 0L && !listening) {
            listening = true;
            Events.on(ScreenOpen.class, Integer.MIN_VALUE, VirtualContainer::screenOpen);
        }
    }

    /**
     * Hides the open container's screen <b>without closing it</b>: the server keeps it open and the
     * player goes back to playing, without seeing the screen. Call it in the same tick the
     * container opened (the end of the tick comes before drawing, so the screen never even
     * appears). Close it later with {@link Inventory#closeContainer}.
     */
    public static void hideScreen() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiContainer) {
            mc.currentScreen = null;
            mc.setIngameFocus();
        }
    }

    private static void screenOpen(ScreenOpen e) {
        if (until == 0L) {
            return;
        }
        GuiScreen s = e.screen();
        if (System.nanoTime() > until || !Callers.active(armedBy)) {
            until = 0L;
            return;
        }
        // A container the server opened (the player's own inventory is not one).
        if (!(s instanceof GuiContainer gc)
                || s instanceof GuiInventory
                || s instanceof GuiContainerCreative) {
            return;
        }
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p == null) {
            return;
        }
        until = 0L;
        // What GuiContainer.initGui would do: the container becomes the open one. The game sets its
        // windowId right afterwards, and the item and click packets go through it — there is just
        // no screen, and no loose cursor.
        p.openContainer = gc.inventorySlots;
        e.cancel();
    }
}
