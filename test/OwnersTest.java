/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.hooks.FrameLook;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.FrameStart;
import dev.xavier.stein.loader.api.event.MissPenalty;
import dev.xavier.stein.loader.api.event.Subscription;
import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.api.helpers.Relation;
import dev.xavier.stein.loader.api.helpers.Relations;
import dev.xavier.stein.loader.draw.LoaderDraw;

import ownertest.a.ModA;
import ownertest.b.ModB;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Who owns what a mod registers, without the game: listeners and drawing descriptions registered in
 * a mod's constructor belong to it (and those of a mod whose constructor throws go away), the
 * package fallback outside the mod's callbacks, a turned-off mod's listeners, world drawers and fog
 * providers skipped, its drawers' time counted for it, and a shared helper's listener that belongs
 * to no mod while each mod's switch follows that mod (its relations, too, count only while it
 * runs). Exits 0 when all is well, 1 on failure. Runs on every loader build.
 */
public final class OwnersTest {

    private static final int LAYER = WorldDraw.Layer.AFTER_TRANSLUCENT.ordinal();

    /** What ModA's drawer spins for, minus a margin. */
    private static final long SPIN_NANOS = 150_000L;

    private static int failures;

    public static void main(String[] args) {
        EventBus bus = EventBus.get();
        bus.host(new LoaderEventHost(new Loader()));

        ModInfo a = mod("a", "ownertest.a.ModA");
        ModInfo bad = mod("bad", "ownertest.bad.ModBad");
        ModInfo b = mod("b", "ownertest.b.ModB");
        List<ModInfo> mods = new ArrayList<>(List.of(a, bad, b));
        ModLoading.Loaded loaded =
                ModLoading.instantiate(mods, mods, OwnersTest.class.getClassLoader());
        ModTimes.init(loaded.owners().toArray(new ModInfo[0]));

        // Registered in the constructors: the mod's own, the failed mod's gone.
        check("instances", "[a, b]", ids(loaded.owners()));
        check("the broken mod failed", "FAILED", bad.state.toString());
        check("listeners", "[a:1000, b:1000]", bus.listeners(ClientTick.End.class).toString());
        check(
                "world drawers",
                "[a:1000, b:1000]",
                Arrays.toString(LoaderDraw.owners("WorldDraw.AFTER_TRANSLUCENT")));
        check("fog providers", "[a:1000]", Arrays.toString(LoaderDraw.owners("FogParams")));

        // Outside any callback (a timer, another thread): by the package of the calling class.
        Subscription later = ModB.later();
        check("package fallback", "[b:1000]", bus.listeners(FrameStart.class).toString());
        later.remove();
        check("the caller", "b", ModB.caller());

        // Everyone on.
        bus.clientTickEnd();
        LoaderDraw.drawLayer(LAYER, 0F);
        fog();
        check("ticks", "1 1", ModA.ticks + " " + ModB.ticks);
        check("draws", "1 1", ModA.draws + " " + ModB.draws);
        check("fog asked", "1", "" + ModA.looks);
        check("drawer time counted for its mod", "true", "" + (ModTimes.spent(0) >= SPIN_NANOS));
        check("not for the other", "true", "" + (ModTimes.spent(1) < SPIN_NANOS));

        // A shared helper: its listener is nobody's, the switch is the caller's.
        ModA.noHitDelay(true);
        check("helper listener", "[:1000]", bus.listeners(MissPenalty.class).toString());
        check("switch on", "true", "" + bus.missPenalty());
        ModA.ally("Steve");
        int version = Relations.version();
        ModA.ally("Steve"); // the same again: no change, nothing announced
        check("relation stated", "[steve]", Relations.players(Relation.ALLY).toString());
        check("same relation again", "" + version, "" + Relations.version());

        // Mod a turned off (player, server or a failed mixin: Loader.applyOff).
        off(bus, Set.of("a"));
        bus.clientTickEnd();
        LoaderDraw.drawLayer(LAYER, 0F);
        fog();
        check("ticks while a is off", "1 2", ModA.ticks + " " + ModB.ticks);
        check("draws while a is off", "1 2", ModA.draws + " " + ModB.draws);
        check("fog while a is off", "1", "" + ModA.looks);
        check("a's switch ignored", "false", "" + bus.missPenalty());
        check("a's relation ignored", "[]", Relations.players(Relation.ALLY).toString());
        check("isActive", "false true", Owners.isActive("a") + " " + Owners.isActive("b"));
        ModB.noHitDelay(true);
        check("b's switch applies", "true", "" + bus.missPenalty());

        // Back on.
        ModA.noHitDelay(true);
        off(bus, Collections.emptySet());
        bus.clientTickEnd();
        LoaderDraw.drawLayer(LAYER, 0F);
        check("ticks after a is back", "2 3", ModA.ticks + " " + ModB.ticks);
        check("draws after a is back", "2 3", ModA.draws + " " + ModB.draws);
        check("a's switch back", "true", "" + bus.missPenalty());
        check("a's relation back", "[steve]", Relations.players(Relation.ALLY).toString());

        if (failures > 0) {
            System.exit(1);
        }
        System.out.println("OwnersTest: ok");
    }

    /** The frame's fog question, as Stein GFX asks it. */
    private static void fog() {
        FrameLook out;
        try {
            var c = FrameLook.class.getDeclaredConstructor();
            c.setAccessible(true); // the Bridge keeps one; a fresh one here
            out = c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        out.part = FrameLook.FOG;
        LoaderDraw.frameLook(out);
    }

    /** What Loader.applyOff does for listeners and drawing. */
    private static void off(EventBus bus, Set<String> ids) {
        Owners.off(ids);
        bus.suspend(ids);
        LoaderDraw.suspend();
    }

    private static ModInfo mod(String id, String entry) {
        return new ModInfo(
                id, id, "1.0", "", "", new File(id + ".steinmod"), List.of(entry), false);
    }

    private static String ids(List<ModInfo> mods) {
        List<String> out = new ArrayList<>();
        for (ModInfo m : mods) {
            out.add(m.id);
        }
        return out.toString();
    }

    private static void check(String name, String expected, String got) {
        if (!expected.equals(got)) {
            failures++;
            System.out.println("FAILED " + name + ": expected " + expected + ", got " + got);
        }
    }
}
