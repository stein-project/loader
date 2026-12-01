/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixintest;

import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;

/**
 * Test mod for the Mixin launch (does not go to the player; the Loader build assembles it into
 * build/test-mods). Its mixin ({@code mixin.GuiIngameMixin}) counts the calls of {@code
 * GuiIngame.showCrosshair} with an {@code @Inject} and a {@code @ModifyReturnValue}; this entry
 * prints the counts every 10 seconds of play.
 *
 * <p>Options: {@code -Dmixintest.hide=true} hides the game's crosshair (the return value changed by
 * the mixin, visible proof); {@code -Dmixintest.throwAfter=N} makes the {@code @Inject} handler
 * throw on its N-th call (the failure guard must turn the mod off and the game carry on).
 */
public final class MixinTest implements SteinMod {

    /** Calls of the {@code @Inject} handler. */
    public static int injects;

    /** Calls of the {@code @ModifyReturnValue} handler. */
    public static int returns;

    public static final boolean HIDE = Boolean.getBoolean("mixintest.hide");

    public static final int THROW_AFTER = Integer.getInteger("mixintest.throwAfter", -1);

    private int ticks;

    public MixinTest() {
        Events.on(ClientTick.End.class, e -> tick());
    }

    private void tick() {
        if (++ticks % 200 == 0) {
            System.out.println(
                    "[mixintest] showCrosshair: inject "
                            + injects
                            + ", modifyReturnValue "
                            + returns);
        }
    }
}
