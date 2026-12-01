/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.mixinedge;

import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;

/**
 * Test mod for the failure guard's ways out (bench only; the Loader build puts it in
 * build/mixin-test-mods). Its mixins count their calls; this entry prints the counts every 10
 * seconds of play. With {@code -Dmixinedge.throwAt=N} the {@code @ModifyArg} handler throws on its
 * N-th call: the mod stops and every handler takes its way out, while the game must carry on
 * exactly as without the mod.
 */
public final class MixinEdge implements SteinMod {

    public static int wrapped;
    public static int wrappedThrew;
    public static int redirected;
    public static int redirectedThrew;
    public static int modifyArgs;
    public static int modifyArg;
    public static int created;
    public static int reads;
    public static int writes;

    public static final int THROW_AT = Integer.getInteger("mixinedge.throwAt", -1);

    private int ticks;

    public MixinEdge() {
        Events.on(ClientTick.End.class, e -> tick());
    }

    private void tick() {
        if (++ticks % 200 == 0) {
            System.out.println(
                    "[mixinedge] wrapOperation "
                            + wrapped
                            + " (original threw "
                            + wrappedThrew
                            + "), redirect "
                            + redirected
                            + " (original threw "
                            + redirectedThrew
                            + "), modifyArgs "
                            + modifyArgs
                            + ", modifyArg "
                            + modifyArg
                            + ", new "
                            + created
                            + ", field read "
                            + reads
                            + ", field write "
                            + writes);
        }
    }
}
