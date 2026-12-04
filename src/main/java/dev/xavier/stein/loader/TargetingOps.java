/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import static dev.xavier.stein.loader.GameOps.mc;
import static dev.xavier.stein.loader.PlayerOps.player;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;

/**
 * The API's aiming (Targeting) and attacks against the game: the pointed entity, attack, swing and
 * interact.
 */
final class TargetingOps {

    private TargetingOps() {}

    static double attackReach() {
        PlayerControllerMP pc = mc().playerController;
        return pc != null && pc.extendedReach() ? 6.0 : 3.0;
    }

    static Object pointedEntity() {
        MovingObjectPosition m = mc().objectMouseOver;
        return m != null && m.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                ? m.entityHit
                : null;
    }

    static boolean attack(Object entity) {
        EntityPlayerSP p = player();
        PlayerControllerMP pc = mc().playerController;
        if (p == null || pc == null || !(entity instanceof Entity)) {
            return false;
        }
        pc.attackEntity(p, (Entity) entity);
        return true;
    }

    static void swing() {
        EntityPlayerSP p = player();
        if (p != null) {
            p.swingItem();
        }
    }

    static boolean interact(Object entity) {
        EntityPlayerSP p = player();
        PlayerControllerMP pc = mc().playerController;
        if (p == null || pc == null || !(entity instanceof Entity)) {
            return false;
        }
        return pc.interactWithEntitySendPacket(p, (Entity) entity);
    }
}
