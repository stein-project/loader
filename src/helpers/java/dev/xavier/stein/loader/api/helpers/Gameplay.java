/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.HitSlowdown;
import dev.xavier.stein.loader.api.event.MissPenalty;
import dev.xavier.stein.loader.api.event.PlayerMove;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.potion.Potion;
import net.minecraft.util.MovementInput;

/**
 * Switches that change how the game itself plays: sprinting and the hit rules of 1.8.
 *
 * <p><b>Servers detect these.</b> Each switch changes what the client sends to the server, and
 * anticheats usually punish it. A mod that offers them should say so to the player and start with
 * them off; all of them start off, at the game's behavior.
 *
 * <p>They are global: there is one of each in the game, not one per mod, and the last call wins.
 * Turning one on registers its listener the first time (until then the events cost nothing). The
 * listeners are shared and never stop as a whole; a switch applies only while the mod that made the
 * last call runs: turned off (by the player or the server), the switch goes back to the game's
 * behavior until the mod returns.
 *
 * <p>Built only on the public API: {@link MissPenalty} (no hit delay), {@link HitSlowdown} (sprint
 * through the hit) and {@link PlayerMove} (sprint in all directions, double tap). Call from the
 * game thread.
 */
@Experimental(since = "0.2.0")
public final class Gameplay {

    private static final float MIN_INPUT = 0.01F;
    private static final int MIN_FOOD_LEVEL = 6;

    private static volatile boolean allDirections;
    private static volatile boolean noHitDelay;
    private static volatile boolean onHit;
    private static volatile boolean noSlow;
    private static volatile boolean doubleTap = true;

    // The mod that made the last call of each switch (null: none): the switch applies while it
    // runs.
    private static volatile String allDirectionsBy;
    private static volatile String noHitDelayBy;
    private static volatile String onHitBy;
    private static volatile String noSlowBy;
    private static volatile String doubleTapBy;

    private static boolean missListening;
    private static boolean hitListening;
    private static boolean moveListening;

    private Gameplay() {}

    /**
     * Sprinting in all directions: with the sprint key pressed, the player also sprints backwards
     * and sideways (the game only allows forwards), with the game's other conditions (hunger, item
     * in use, blindness, sneaking, wall).
     *
     * @param on true to allow it
     */
    public static void setSprintAllDirections(boolean on) {
        allDirections = on;
        allDirectionsBy = Callers.caller();
        if (on) {
            listenMove();
        }
    }

    /**
     * "No Hit Delay": removes the penalty of 1.8 itself for missing a hit — when the click hits
     * nothing, the game locks hits for ten ticks (half a second), and whoever clicks fast spends
     * half the time inside that window. Turned on, every click that misses sends the arm animation
     * to the server.
     *
     * @param on true to remove the lock
     */
    public static void setNoHitDelay(boolean on) {
        noHitDelay = on;
        noHitDelayBy = Callers.caller();
        if (on && !missListening) {
            missListening = true;
            Events.on(
                    MissPenalty.class,
                    e -> {
                        if (noHitDelay && Callers.active(noHitDelayBy)) {
                            e.cancel();
                        }
                    });
        }
    }

    /**
     * Sprinting survives the hit: 1.8's "sprint reset" (every hit that knocks back drops sprinting)
     * no longer happens. The client tells the server when it starts and when it stops sprinting, so
     * the server sees hit after hit with the player sprinting.
     *
     * @param on true to keep sprinting through the hit
     */
    public static void setSprintOnHit(boolean on) {
        onHit = on;
        onHitBy = Callers.caller();
        if (on) {
            listenHit();
        }
    }

    /**
     * Together with {@link #setSprintOnHit}: the hit also does not brake the player (1.8 cuts the
     * horizontal speed to 60% on every hit that knocks back). No effect with sprinting off.
     *
     * @param on true to keep the speed on hits
     */
    public static void setNoHitSlowdown(boolean on) {
        noSlow = on;
        noSlowBy = Callers.caller();
        if (on) {
            listenHit();
        }
    }

    /**
     * Sprinting from double-tapping forward: on (the game's behavior), tapping forward twice starts
     * sprinting; off, only the sprint key does. This one only removes a way of pressing: the client
     * sends exactly what a player who never double-taps sends.
     *
     * @param on false to stop the double tap from starting a sprint
     */
    public static void setDoubleTapSprint(boolean on) {
        doubleTap = on;
        doubleTapBy = Callers.caller();
        if (!on) {
            listenMove();
        }
    }

    /**
     * Stops sprinting now, as letting go of the forward key for a moment does: the game starts it
     * again by its own rules (forward and the sprint key held). Whoever also lets go of the sprint
     * key until the next tick ({@code Keys.Binding.hold}) makes the client tell the server it
     * stopped and, one tick later, that it started.
     */
    public static void stopSprinting() {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p != null) {
            p.setSprinting(false);
        }
    }

    private static void listenHit() {
        if (hitListening) {
            return;
        }
        hitListening = true;
        Events.on(
                HitSlowdown.class,
                e -> {
                    if (onHit && Callers.active(onHitBy)) {
                        e.keepSprint(true);
                    }
                    if (noSlow && Callers.active(noSlowBy)) {
                        e.keepSpeed(true);
                    }
                });
    }

    private static void listenMove() {
        if (moveListening) {
            return;
        }
        moveListening = true;
        Events.on(PlayerMove.class, e -> move(e.player()));
    }

    /**
     * Before the game moves the player: the double tap's timer (armed by the first tap, 7 ticks) is
     * zeroed, so the next tap only arms it again; and, in all directions, sprinting comes back with
     * the sprint key held whatever the direction.
     */
    private static void move(EntityPlayerSP p) {
        if (allDirections && !p.isSprinting() && Callers.active(allDirectionsBy)) {
            sprintAll(p);
        }
        if (!doubleTap && Callers.active(doubleTapBy)) {
            p.sprintToggleTimer = 0;
        }
    }

    private static void sprintAll(EntityPlayerSP p) {
        Minecraft mc = Minecraft.getMinecraft();
        MovementInput input = p.movementInput;
        if (Math.abs(input.moveForward) < MIN_INPUT && Math.abs(input.moveStrafe) < MIN_INPUT) {
            return;
        }
        if (!mc.gameSettings.keyBindSprint.isKeyDown()) {
            return;
        }
        boolean fed =
                p.getFoodStats().getFoodLevel() > MIN_FOOD_LEVEL || p.capabilities.allowFlying;
        if (!fed
                || p.isUsingItem()
                || p.isPotionActive(Potion.blindness)
                || p.isSneaking()
                || p.isCollidedHorizontally) {
            return;
        }
        p.setSprinting(true);
    }
}
