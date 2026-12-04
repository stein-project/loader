/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package ownertest.a;

import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.draw.FogParams;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.helpers.Gameplay;
import dev.xavier.stein.loader.api.helpers.Relation;
import dev.xavier.stein.loader.api.helpers.Relations;

/**
 * OwnersTest's first mod: registers a listener, a world drawer and an entity look in its
 * constructor.
 */
public final class ModA implements SteinMod {

    public static int ticks;
    public static int draws;
    public static int looks;

    public ModA() {
        Events.on(ClientTick.End.class, e -> ticks++);
        WorldDraw.register(
                WorldDraw.Layer.AFTER_TRANSLUCENT,
                pt -> {
                    draws++;
                    spin();
                });
        FogParams.register(fog -> looks++);
    }

    /** Turns a shared helper's switch on, as the mod would from an option. */
    public static void noHitDelay(boolean on) {
        Gameplay.setNoHitDelay(on);
    }

    /** States a relation through the shared helper, as a clan mod would every tick. */
    public static void ally(String nick) {
        Relations.setPlayer("a-list", nick, Relation.ALLY);
    }

    /** Some measurable time. */
    static void spin() {
        long end = System.nanoTime() + 200_000L;
        while (System.nanoTime() < end) {
            Thread.onSpinWait();
        }
    }
}
