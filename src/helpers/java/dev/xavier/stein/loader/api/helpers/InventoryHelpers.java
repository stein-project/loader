/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import static dev.xavier.stein.loader.api.Inventory.ARMOR_START;
import static dev.xavier.stein.loader.api.Inventory.SIZE;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Inventory;
import dev.xavier.stein.loader.api.Stacks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

import java.util.function.Predicate;

/**
 * Searches and multi-click moves over the player's inventory: what many mods write on top of {@link
 * Inventory}'s reads and raw clicks.
 *
 * <p>Built only on the public API ({@link Inventory}, {@link Stacks}) and the game's own classes.
 * Every move is real clicks: the server gets the same packets a player's clicks send. Game thread
 * only.
 */
@Experimental(since = "0.2.0")
public final class InventoryHelpers {

    private InventoryHelpers() {}

    // --- searching ---

    /**
     * How many items in the inventory (hotbar and bag, 0-35) pass the test, summing the stacks:
     * {@code InventoryHelpers.count(s -> Stacks.is(s, "arrow"))}.
     *
     * @param which the test, given each stack (never null)
     * @return the item count
     */
    public static int count(Predicate<Object> which) {
        int n = 0;
        for (int i = 0; i < ARMOR_START; i++) {
            Object s = Inventory.stack(i);
            if (s != null && which.test(s)) {
                n += Stacks.count(s);
            }
        }
        return n;
    }

    /**
     * The first inventory index from {@code from} to {@code to} (inclusive) whose stack passes the
     * test, or -1.
     *
     * @param test the test, given each stack (never null)
     * @param from the first index
     * @param to the last index
     * @return the index, or -1
     */
    public static int find(Predicate<Object> test, int from, int to) {
        for (int i = Math.max(0, from); i <= Math.min(SIZE - 1, to); i++) {
            Object s = Inventory.stack(i);
            if (s != null && test.test(s)) {
                return i;
            }
        }
        return -1;
    }

    /** The first empty index in the hotbar and bag (0-35), as the game searches; -1 if full. */
    public static int firstEmpty() {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        return p == null ? -1 : p.inventory.getFirstEmptyStack();
    }

    /**
     * How many more items fit in the slot of the current window: its limit, or what is missing to
     * fill the stack that is there (0 for an unknown slot).
     *
     * @param slot the slot
     * @return the room
     */
    public static int room(int slot) {
        Slot s = slot(slot);
        if (s == null) {
            return 0;
        }
        ItemStack there = s.getStack();
        if (there == null) {
            return s.getSlotStackLimit();
        }
        return Math.max(
                0, Math.min(s.getSlotStackLimit(), there.getMaxStackSize()) - there.stackSize);
    }

    /**
     * Do the two stacks join into one (same item, same damage, same data)?
     *
     * @param a a stack (ItemStack)
     * @param b another stack
     * @return true if they stack
     */
    public static boolean stacksWith(Object a, Object b) {
        return a instanceof ItemStack x
                && b instanceof ItemStack y
                && x.getItem() == y.getItem()
                && x.getMetadata() == y.getMetadata()
                && ItemStack.areItemStackTagsEqual(x, y);
    }

    // --- armour ---

    /**
     * Which piece this item is worn on ({@link Inventory#BOOTS}...{@link Inventory#HELMET}), or -1
     * if it is not armour.
     *
     * @param stack a stack (ItemStack), or null
     * @return the piece, or -1
     */
    public static int armorPiece(Object stack) {
        if (!(stack instanceof ItemStack s) || !(s.getItem() instanceof ItemArmor armor)) {
            return -1;
        }
        // the game's armorType: 0 helmet ... 3 boots; the piece follows the inventory index
        // (0 boots ... 3 helmet).
        return 3 - armor.armorType;
    }

    /**
     * The item's armour points (the half-armour it gives, without enchantment), or 0 if it is not
     * armour.
     *
     * @param stack a stack (ItemStack), or null
     * @return the points
     */
    public static int armorValue(Object stack) {
        if (!(stack instanceof ItemStack s) || !(s.getItem() instanceof ItemArmor armor)) {
            return 0;
        }
        return armor.damageReduceAmount;
    }

    // --- moving (each one, two or three clicks) ---

    /**
     * Moves the stack of one slot of the current window to another (with the cursor empty): picks
     * it up, puts it down and, if the target had something, puts that back where the first was.
     *
     * @param from the slot it leaves
     * @param to the slot it goes to
     * @return false if nothing was moved
     */
    public static boolean move(int from, int to) {
        if (from == to || Inventory.cursor() != null || Inventory.slotStack(from) == null) {
            return false;
        }
        if (!Inventory.pickup(from) || !Inventory.pickup(to)) {
            return false;
        }
        return Inventory.cursor() == null || Inventory.pickup(from);
    }

    /**
     * Puts on the armour that is at an inventory index, in its piece's slot. With the slot empty, a
     * shift+click; occupied, it swaps (the old one goes to where the new one was). Only with the
     * player's inventory as the current window.
     *
     * @param inventoryIndex where the armour is
     * @return false if nothing was done
     */
    public static boolean equip(int inventoryIndex) {
        int piece = armorPiece(Inventory.stack(inventoryIndex));
        if (piece < 0 || inventoryIndex == ARMOR_START + piece) {
            return false;
        }
        int from = Inventory.slotOf(inventoryIndex);
        int to = Inventory.slotOf(ARMOR_START + piece);
        if (from < 0 || to < 0) {
            return false;
        }
        return Inventory.armor(piece) == null ? Inventory.quickMove(from) : move(from, to);
    }

    /**
     * Takes the armour off a piece into the bag or the hotbar (shift+click). False if there is no
     * armour or no room.
     *
     * @param piece {@link Inventory#BOOTS}...{@link Inventory#HELMET}
     * @return false if nothing was done
     */
    public static boolean unequip(int piece) {
        int slot = Inventory.slotOf(ARMOR_START + piece);
        if (Inventory.armor(piece) == null || slot < 0 || firstEmpty() < 0) {
            return false;
        }
        return Inventory.quickMove(slot);
    }

    private static Slot slot(int slot) {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        Container c = p == null ? null : p.openContainer;
        return c == null || slot < 0 || slot >= c.inventorySlots.size() ? null : c.getSlot(slot);
    }
}
