/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package ownertest.bad;

import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;

/** OwnersTest's broken mod: registers, then its constructor throws. */
public final class ModBad implements SteinMod {

    public ModBad() {
        Events.on(ClientTick.End.class, e -> {});
        WorldDraw.register(WorldDraw.Layer.AFTER_TRANSLUCENT, pt -> {});
        throw new IllegalStateException("ModBad fails on purpose");
    }
}
