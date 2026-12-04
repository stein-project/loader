/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package ownertest.b;

import dev.xavier.stein.loader.api.Mods;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.FrameStart;
import dev.xavier.stein.loader.api.event.Subscription;
import dev.xavier.stein.loader.api.helpers.Gameplay;

/** OwnersTest's second mod: the same in its constructor, and more from outside any callback. */
public final class ModB implements SteinMod {

    public static int ticks;
    public static int draws;
    public static int frames;

    public ModB() {
        Events.on(ClientTick.End.class, e -> ticks++);
        WorldDraw.register(WorldDraw.Layer.AFTER_TRANSLUCENT, pt -> draws++);
    }

    /** Registered from a timer or another thread: the owner comes from this class's package. */
    public static Subscription later() {
        return Events.on(FrameStart.class, e -> frames++);
    }

    /** Who the API sees calling. */
    public static String caller() {
        return Mods.caller();
    }

    public static void noHitDelay(boolean on) {
        Gameplay.setNoHitDelay(on);
    }
}
